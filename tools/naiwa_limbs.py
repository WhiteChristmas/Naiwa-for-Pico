"""Rebuild the fused torso band and generate closed, independently posed limbs."""
import numpy as np

GOLD = np.array([.947, .64, .05])
CREAM = np.array([.89, .807, .651])
BROWN = np.array([.117, .063, .014])
SHOULDER = np.array([.82, 3.33, .36])
UPPER = .86
LOWER = .86


def smooth(t):
    u = np.clip(t, 0, 1)
    return u*u*(3-2*u)


def boundary(points, faces, height):
    edges = np.concatenate([faces[:, [i, (i+1)%3]] for i in range(3)])
    edges, counts = np.unique(np.sort(edges, axis=1), axis=0, return_counts=True)
    rim = edges[(counts == 1) & (abs(points[edges[:,0],1]-height) < .16)]
    neighbors = {}
    for a,b in rim:
        neighbors.setdefault(a, []).append(b)
        neighbors.setdefault(b, []).append(a)
    assert all(len(v)==2 for v in neighbors.values())
    order = [max(neighbors, key=lambda i: points[i,2])]
    for _ in range(len(neighbors)-1):
        i = order[-1]
        order.append(next(j for j in neighbors[i] if len(order)==1 or j!=order[-2]))
    assert len(set(order)) == len(neighbors) and order[0] in neighbors[order[-1]]
    if points[order[1],0] < points[order[-1],0]:
        order = order[:1]+order[:0:-1]
    return np.array(order)


def bridge(lower, upper):
    """Zip two circular contours with different tessellations."""
    a = b = 0
    m,n = len(lower),len(upper)
    while a<m or b<n:
        i,j = lower[a%m],upper[b%n]
        if (a+1)*n <= (b+1)*m:
            a += 1
            yield i,lower[a%m],j
        else:
            b += 1
            yield i,upper[b%n],j


def normals(xyz, faces):
    a,b,c = xyz[faces].transpose(1,0,2)
    cross = np.cross(b-a,c-a)
    out = np.zeros_like(xyz)
    for k in range(3):
        np.add.at(out,faces[:,k],cross)
    length = np.linalg.norm(out,axis=1,keepdims=True)
    assert length.min() > 1e-10
    return out/length


def soften_join(points, tris):
    # Relax the irregular source loops into the regular rings. Fade the
    # correction out before reaching the legs or the original face.
    i,j = np.concatenate([tris[:,[0,1]],tris[:,[1,2]],tris[:,[2,0]]]).T
    y = points[:,1]
    influence = smooth((y-1.86)/.15)*smooth((4.13-y)/.18)
    use = influence[i]>0
    i,j = i[use],j[use]
    ids, src = np.unique(i,return_inverse=True)
    degree = np.bincount(src)[:,None]
    step = .48*influence[ids,None]
    for _ in range(18):
        mean = np.stack([np.bincount(src,points[j,k]) for k in range(3)],axis=1)/degree
        points[ids] += step*(mean-points[ids])
    n = normals(points,tris)
    for _ in range(4):
        mean = np.stack([np.bincount(src,n[j,k]) for k in range(3)],axis=1)/degree
        n[ids] += step*(mean-n[ids])
    return n/np.linalg.norm(n,axis=1,keepdims=True)


def torso(xyz, colors, faces):
    # Keep both original ends and sew the new belly directly into their edge loops.
    heights = xyz[faces,1]
    bottom, top = faces[heights.max(1)<2.04], faces[heights.min(1)>3.93]
    low, high = boundary(xyz,bottom,2.04), boundary(xyz,top,3.93)
    pieces = [xyz]
    shades = [colors]
    seams = []
    last = low
    offset = len(xyz)
    curve = np.array([
        # y, half width, front, back
        [2.04,1.16,1.23,1.17], [2.2,1.20,1.30,1.23], [2.42,1.22,1.35,1.26],
        [2.65,1.205,1.34,1.25], [2.85,1.17,1.30,1.22], [3.1,1.09,1.21,1.14],
        [3.3,1.00,1.10,1.05], [3.5,.89,.95,.96], [3.7,.78,.79,.86],
        [3.93,.65,.64,.75],
    ])
    angle = np.arange(160)*2*np.pi/160
    for y in np.linspace(2.066,3.906,80):
        radius,front,back = [np.interp(y,curve[:,0],axis) for axis in curve.T[1:]]
        x = radius*np.sin(angle)
        z = .5*(front-back+(front+back)*np.cos(angle))
        ring = np.stack([x,np.full_like(x,y),z],axis=1)
        patch = (x/1.12)**2 + ((y-2.82)/.79)**2
        mix = smooth((1.045-patch)/.095)*(z>0)
        pieces.append(ring)
        shades.append(GOLD+mix[:,None]*(CREAM-GOLD))
        loop = np.arange(offset, offset+len(ring))
        seams.extend(bridge(last,loop))
        offset += len(loop)
        last = loop
    seams.extend(bridge(last,high))
    tris = np.vstack([bottom,top,seams])
    used, remap = np.unique(tris.ravel(),return_inverse=True)
    points = np.vstack(pieces)[used]
    tris = remap.reshape(-1,3)
    n = soften_join(points,tris)
    # A rip or a doubled triangle on a cut edge is visible when the arms rise.
    edges = np.concatenate([tris[:,[0,1]],tris[:,[1,2]],tris[:,[2,0]]])
    at_join = np.all((points[edges,1]>1.90) & (points[edges,1]<4.11),axis=1)
    _,counts = np.unique(np.sort(edges[at_join],axis=1),axis=0,return_counts=True)
    assert np.all(counts == 2), "Open or overlapping edges in the rebuilt torso"
    return points, n, np.vstack(shades)[used], tris


def capsule(length, r0, r1, depth=1., steps=24):
    """Round both ends, with a gently tapered shaft along local +Y."""
    angles = np.arange(steps)*2*np.pi/steps
    profiles = [(r0*np.sin(t),r0*np.cos(t)) for t in np.linspace(-np.pi/2,0,9)[1:]]
    profiles += [(length*t, (1-t)*r0+t*r1+.03*r0*np.sin(np.pi*t)) for t in np.linspace(.1,.9,9)]
    profiles += [(length+r1*np.sin(t),r1*np.cos(t)) for t in np.linspace(0,np.pi/2,9)[:-1]]
    points = [[0,-r0,0]]
    triangles = []
    for y,r in profiles:
        loop = np.arange(len(points),len(points)+steps)
        points.extend(np.stack([r*np.sin(angles),np.full(steps,y),depth*r*np.cos(angles)],axis=1))
        if len(points)==steps+1:
            triangles.extend((0,j,i) for i,j in zip(loop,np.roll(loop,-1)))
        else:
            triangles.extend(bridge(loop-steps,loop))
    triangles.extend((i,j,len(points)) for i,j in zip(loop,np.roll(loop,-1)))
    points.append([0,length+r1,0])
    return np.array(points),np.array(triangles)


def limbs(sign):
    # Separate rounded shells overlap at joints throughout the entire range of motion.
    for part,length,r0,r1 in (("arm",UPPER,.292,.237), ("elbow",LOWER-.105,.243,.152)):
        points,faces = capsule(length,r0,r1)
        yield part,points,faces,GOLD
    points,faces = capsule(.12,.165,.157,.59)
    yield "hand", points, faces, BROWN
    for x,y,span,tilt in [(-.106,.164,.144,.105),(0,.19,.171,0),(.106,.164,.145,-.12),
                          (-.122,.054,.135,.92)]:
        points,faces = capsule(span,.061,.048,steps=12)
        a = sign*tilt
        c,s = np.cos(a),np.sin(a)
        points = points @ np.array([[c,s,0],[-s,c,0],[0,0,1]])
        points += [sign*x,y,.018]
        yield "hand",points,faces,BROWN

def arms(name, p, sign, bounce):
    """Angles in chest space: pitch toward the viewer, roll away from the midline."""
    def beat(n=1):
        return np.sin(n*2*np.pi*p)

    def hold(fade=.22):
        return smooth(min(p,1-p)/fade)

    def pulse(center,half):
        return .5+.5*np.cos(np.pi*min(1.,abs(p-center)/half))

    # Upper arm, forearm and palm each rotate from a local +Y axis.
    rest = np.array([[35,-137], [43,97], [10,91]],dtype=float)
    rest[:,1] += np.array([3, -4, -7]) * sign*bounce
    target = rest.copy()
    amount = 0.
    palm_turn = 0.
    if (name=="wave" and sign==1) or name=="hello":
        amount = hold(.24)
        swing = beat(3)
        target = [[18,-76],[9,5+21*swing],[0,5+34*swing]]
    elif name in ("clap", "rub"):
        amount = hold(.18)
        gap = .5-.5*np.cos(8*np.pi*p) if name=="clap" else 0.
        slide = 7*sign*beat(4) if name=="rub" else 0.
        target = [[75-15*gap,-163+28*gap],[24+14*gap,90-14*gap+slide],[0,0]]
        palm_turn = -90*sign
    elif name=="hug":
        amount = hold(.27)
        target = [[31,-103], [62,18], [44,32]]
    elif name=="salute" and sign==1:
        amount = hold(.24)
        target = [[21,-57],[4,48],[2,64]]
    elif name=="fly":
        amount = hold(.23)
        target = [[8,-93+17*beat(2)],[0,-98+20*beat(2)],[4,-88+18*beat(2)]]
    elif name in ("stretch","cheer","surprise"):
        amount = hold(.34) if name!="surprise" else pulse(.27,.25)
        target = [[12,-58],[6,2],[0,7+8*beat(3)]]
    elif name=="dance":
        amount = hold(.18)
        target = [[19,-95+24*sign*beat()],[15,12+28*sign*beat(2)],[5,24+35*sign*beat(2)]]
    elif name=="shy":
        amount = hold(.27)
        target = [[45,-124], [22,46+3*beat(3)], [2,21]]
    elif name=="puzzle" and sign==1:
        amount = hold(.24)
        target = [[24,-62], [5,40+6*beat(4)], [4,56+8*beat(4)]]
    elif name=="shrug":
        amount = hold(.26)
        target = [[29,-133], [26,-39+4*beat(3)], [5,-81]]
        palm_turn = 75*sign
    elif name=="proud":
        amount = hold(.28)
        target = [[14,-124], [28,130], [15,142]]
    elif name=="sneeze":
        amount = pulse(.57,.26) if sign==1 else .48*pulse(.57,.25)
        target = [[45,-112], [28,44], [6,38]]
    elif name=="shiver":
        amount = hold()
        target = [[43,-132], [33,58+4*beat(9)], [2,58]]
    elif name=="robot":
        amount = hold(.16)
        snap = np.tanh(5*beat(2))*sign
        target = [[14,-96+13*snap], [3,89-85*snap], [8,94]]
    elif name=="disco":
        amount = hold(.14)*(.5+.5*sign*beat(2))
        target = [[12,-53], [5,-34], [2,-29]]
    elif name=="gaga":
        amount = pulse(.8,.20) if sign==1 else .45*pulse(.8,.20)
        target = [[18,-80],[15,17],[5,5]]
    elif name=="pat":
        amount = hold(.16)*(.5+.5*sign*beat(3))
        target = [[47,-134],[53,84],[16,87]]
    elif name=="think" and sign==1:
        amount = hold(.26)
        target = [[36,-107],[26,37],[1,35]]
    elif name in ("explain","chat") and sign==1:
        amount = hold(.3)
        target = [[35,-105],[42,2+12*beat(2)],[10,14]]
    elif name in ("march","kick","stomp"):
        amount = hold(.21)
        target = [[20+17*sign*beat(2),-125],[31+22*sign*beat(2),195],[14,192]]
    elif name=="bow":
        amount = pulse(.49,.43)
        target = [[27,-125],[37,173],[15,159]]

    angles = rest+(np.array(target)-rest)*amount
    angles[:,1] *= sign
    origin = SHOULDER * [sign,1,1]
    for part,(pitch,roll),length in zip(("arm","elbow","hand"),angles,(UPPER,LOWER,0)):
        yield part, origin, pitch, palm_turn*amount if part=="hand" else 0., roll
        a,b = np.deg2rad([pitch,roll])
        origin = origin + length*np.array([-np.cos(a)*np.sin(b),np.cos(a)*np.cos(b),np.sin(a)])

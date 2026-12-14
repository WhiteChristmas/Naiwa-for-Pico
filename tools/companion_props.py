"""Original procedural accessories and a miniature workspace, in Y-up coordinates."""
import numpy as np


def oval(center, radius, color, tilt=0, sides=20):
    # Single poles, closed longitude seam.
    rows = 10
    points = [(0, -1, 0)]
    faces = []
    for row in range(1, rows):
        angle = np.pi * (row / rows - .5)
        for i in range(sides):
            t = 2 * np.pi * i / sides
            points.append((np.cos(t)*np.cos(angle), np.sin(angle), np.sin(t)*np.cos(angle)))
    top = len(points)
    points.append((0, 1, 0))
    for i in range(sides):
        a, b = i+1, (i+1) % sides+1
        faces.append((0, a, b))
        for _ in range(rows-2):
            faces.extend(((a, a+sides, b), (b, a+sides, b+sides)))
            a, b = a+sides, b+sides
        faces.append((top, b, a))
    p = np.array(points) * radius
    c, s = np.cos(tilt), np.sin(tilt)
    p[:, :2] = p[:, :2] @ [[c, s], [-s, c]]
    return p + center, np.array(faces), color


def box(center, size, color):
    vertices, faces = [], []
    for axis in range(3):
        for sign in (-1, 1):
            k = len(vertices)
            for u, v in ((-1,-1),(1,-1),(1,1),(-1,1)):
                vertices.append(np.roll((sign, u*sign, v), axis))
            faces.extend(((k,k+1,k+2),(k,k+2,k+3)))
    return np.array(vertices) * size * .5 + center, np.array(faces), color


def props():
    navy, teal, coral = (.035,.066,.14), (.055,.66,.59), (.96,.19,.095)
    cream, wood, gold = (.97,.85,.62), (.58,.235,.085), (1.,.58,.09)
    yield "cap", oval((0,5.04,.2), (.49,.37,.49), coral)
    yield "cap", oval((0,4.965,.205), (.54,.125,.55), cream)
    yield "cap", oval((0,5.445,.2), (.144,.144,.144), cream)
    yield "cap", oval((0,5.15,.67), (.094,.092,.034), gold)
    for sign in (-1,1):
        for x, size, color in ((.493,.11,navy),(.592,.11,teal),(.682,.066,gold)):
            yield "cans", oval((sign*x,4.61,.12), (size,.245 if x<.68 else .105,.207 if x<.68 else .1),color)
    for t in np.linspace(0,np.pi,17):
        yield "cans", oval((.54*np.cos(t),4.67+.47*np.sin(t),.12),(.105,.068,.1),navy,t)
    # Low round platform and a color-block rug.
    yield "room", oval((0,-.12,0),(2.48,.115,1.56),navy)
    yield "room", oval((0,-.07,0),(2.38,.087,1.45),teal)
    yield "room", oval((0,-.01,.06),(1.36,.033,.95),cream)
    for sign in (-1,1):
        yield "room", box((1.66+sign*.4,.42,-.38),(.105,.96,.54),wood)
    yield "room", box((1.66,.93,-.38),(1.18,.12,.82),wood)
    yield "room", box((1.66,1.03,-.37),(.85,.07,.56),navy)
    yield "room", box((1.66,1.33,-.62),(.88,.6,.075),navy)
    yield "room", box((1.66,1.33,-.572),(.78,.49,.025),(.07,.25,.38))
    for i, length in enumerate((.4,.29,.52,.34)):
        yield "room", box((1.38+length/2,1.48-.09*i,-.552),(length,.032,.012),cream if i%2 else teal)
    for i in range(4):
        yield "room", box((1.66,1.07,-.47+.065*i),(.67,.01,.033),(.18,.28,.38))
    yield "room", oval((-1.68,.24,-.38),(.37,.39,.37),coral)
    yield "room", oval((-1.68,.5,-.38),(.4,.095,.4),cream)
    for i in range(7):
        t = (i-3)*.29
        yield "room", oval((-1.68-.39*np.sin(t),.85+.12*np.cos(t*3),-.38+.15*np.sin(i*2)),
                           (.125,.56,.145),(.05,.38+.05*i,.18),t)

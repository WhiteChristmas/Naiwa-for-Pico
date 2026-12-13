package com.example.picospatialdemo.pa7f3c912.ui.voice

enum class PetMove(val label: String, val ms: Long) {
    wave("挥手", 2400), hello("举手", 2600), clap("鼓掌", 2400), hug("抱抱", 2800),
    salute("敬礼", 2100), bow("鞠躬", 2100), wink("眨眼", 1600), cheer("欢呼", 1300),
    dance("跳舞", 3050), gaga("嘎嘎", 1320), fly("展翅", 3000), sway("摇摆", 2300),
    kick("踢腿", 1700), march("踏步", 2000), stomp("跺脚", 1800), jump("蹦跳", 1500),
    pat("拍肚皮", 1800), rub("搓手", 2000), laugh("大笑", 1400), surprise("惊讶", 1400),
    peek("张望", 3400), stretch("伸懒腰", 3100), sleep("打盹", 4400), shrink("缩身", 2100),
    nod("点头", 1200), shake("摇头", 1600), listen("聆听", 2600), think("思考", 3200),
    work("忙碌", 1800), talk("说话", 1600), chat("闲聊", 1900), explain("讲解", 2200),
    shy("害羞", 2800), puzzle("挠头", 2600), shrug("摊手", 2200), proud("得意", 2600),
    sneeze("喷嚏", 1800), shiver("发抖", 2100), robot("机械舞", 3200), disco("迪斯科", 3400);

    companion object {
        const val LIMIT = 12
        val demo = listOf(wave, wink, dance, clap, hug, bow)
        fun restore(value: String?) = value?.split(',')?.mapNotNull { id ->
            entries.find { it.name == id }
        }?.take(LIMIT) ?: demo
    }
}

enum class IdleStyle(val label: String) {
    QUIET("安静"), NORMAL("自然"), PLAYFUL("活泼");

    fun cycle(): List<Pair<String, Long>> {
        val breath = "idle" to 7200L
        val moves = when (this) {
            QUIET -> return listOf(breath)
            NORMAL -> listOf(PetMove.peek, PetMove.stretch, PetMove.rub, PetMove.wink, PetMove.sleep, PetMove.sway)
            PLAYFUL -> listOf(PetMove.wave, PetMove.sway, PetMove.wink, PetMove.pat, PetMove.fly,
                PetMove.jump, PetMove.hello, PetMove.rub, PetMove.clap, PetMove.cheer, PetMove.robot, PetMove.disco)
        }
        return buildList {
            for ((index, move) in moves.shuffled().withIndex()) {
                if (this@IdleStyle == NORMAL || index % 2 == 0) add(breath)
                add(move.name to move.ms)
            }
        }
    }
}

data class Preview(val move: PetMove, val number: Int, val total: Int, val serial: Long, val isBreak: Boolean = false)

package net.millida.launcher.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BootTraceTest {
    private var clock = 1_000L
    private val marks = mutableListOf<BootMark>()
    private val trace = BootTrace("launch", { clock }) { marks += it }

    private fun phases() = marks.map { "${it.data["step"]?.content}:${it.data["phase"]?.content}" }

    @Test
    fun `шаг размечается началом, четвертями и концом со временем`() {
        trace.enter("assets", 0, 100)
        clock += 500
        trace.enter("assets", 26, 100)
        trace.enter("assets", 30, 100)
        trace.enter("assets", 80, 100)
        clock += 1_500
        trace.finish()
        assertEquals(listOf("assets:start", "assets:progress", "assets:progress", "assets:done"), phases())
        assertEquals("25", marks[1].data["pct"]?.content)
        assertEquals("75", marks[2].data["pct"]?.content)
        assertEquals(2_000L, marks[3].durationMs)
        assertEquals(true, marks[3].ok)
        assertEquals("boot", marks[0].data["screen"]?.content)
    }

    @Test
    fun `новый шаг закрывает прошлый`() {
        trace.enter("client")
        clock += 3_000
        trace.enter("libraries")
        clock += 3_000
        trace.finish()
        assertEquals(listOf("client:start", "client:done", "libraries:start", "libraries:done"), phases())
        assertEquals(3_000L, marks[1].durationMs)
    }

    @Test
    fun `быстрый шаг без отказа молчит`() {
        trace.enter("install")
        clock += 200
        trace.enter("runtime")
        clock += 200
        trace.finish()
        assertEquals(0, marks.size)
    }

    @Test
    fun `отказ несёт шаг и короткий код, завершение без шага молчит`() {
        trace.finish()
        assertEquals(0, marks.size)
        trace.enter("runtime")
        clock += 10
        trace.fail(IllegalStateException("нет места на диске"))
        assertEquals(listOf("runtime:start", "runtime:fail"), phases())
        assertEquals(false, marks[1].ok)
        assertEquals(true, marks[1].data["code"]?.content?.isNotEmpty())
    }

    @Test
    fun `отказ до первого шага помечен как prepare`() {
        trace.fail(RuntimeException("сессия"))
        assertEquals(listOf("prepare:fail"), phases())
        assertNull(marks[0].durationMs)
    }

    @Test
    fun `первый экран идёт одной отметкой со временем от старта процесса`() {
        val mark = BootTrace.firstScreen("home", 2_400)
        assertEquals("first_screen", mark.data["step"]?.content)
        assertEquals("home", mark.data["view"]?.content)
        assertEquals(2_400L, mark.durationMs)
    }
}

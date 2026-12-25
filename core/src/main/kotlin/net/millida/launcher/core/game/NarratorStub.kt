package net.millida.launcher.core.game

import java.io.File

/**
 * The phone has no flite library, and the game's narrator (the text2speech
 * library) ends the game at start without it. From text2speech 1.17.9 on
 * (Minecraft 1.20.5 and newer) that is what happens, so only a launch whose
 * libraries carry such a version gets the silent stand-in; older libraries and
 * games without one are left exactly as they are.
 *
 * The stand-in takes the library's place instead of going in front of it:
 * Forge and NeoForge turn every class path jar into a module, and two modules
 * exporting com.mojang.text2speech stop the game at start (ResolutionException,
 * 1.10.15, 15.12.2026).
 */
object NarratorStub {
    private const val FIRST_BROKEN = "1.17.9"
    private val jarName = Regex("""^text2speech-(\d+(?:\.\d+)*)(?:[-.].*)?\.jar$""")

    /** The text2speech version among the class path entries, or null when there is none. */
    fun libraryVersion(classpath: List<File>): String? =
        classpath.firstNotNullOfOrNull { jarName.matchEntire(it.name)?.groupValues?.get(1) }

    fun needed(classpath: List<File>): Boolean =
        libraryVersion(classpath)?.let { compare(it, FIRST_BROKEN) >= 0 } ?: false

    /** The class path with the stand-in where the library was, and no copy of the library left. */
    fun swap(classpath: List<File>, stub: File): List<File> {
        val out = ArrayList<File>(classpath.size)
        var placed = false
        for (entry in classpath) {
            if (jarName.matches(entry.name)) {
                if (!placed) out += stub
                placed = true
            } else if (entry != stub) {
                out += entry
            }
        }
        return out
    }

    /** The same swap for arguments that spell the class path out themselves. */
    fun swapArguments(arguments: List<String>, classpath: List<File>, stub: File): List<String> {
        val library = classpath.filter { jarName.matches(it.name) }.map { it.absolutePath }
        if (library.isEmpty()) return arguments
        return arguments.map { argument -> library.fold(argument) { acc, path -> acc.replace(path, stub.absolutePath) } }
    }

    internal fun compare(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }
}

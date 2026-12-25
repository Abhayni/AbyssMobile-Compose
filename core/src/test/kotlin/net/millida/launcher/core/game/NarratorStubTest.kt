package net.millida.launcher.core.game

import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class NarratorStubTest {
    private fun cp(vararg names: String) = names.map { File("/g/libraries/$it") }

    @Test
    fun oldLibraryIsLeftAlone() {
        assertFalse(NarratorStub.needed(cp("com/mojang/text2speech/1.16.7/text2speech-1.16.7.jar")))
        assertFalse(NarratorStub.needed(cp("com/mojang/text2speech/1.10.3/text2speech-1.10.3.jar")))
    }

    @Test
    fun brokenLibrariesGetTheStub() {
        for (v in listOf("1.17.9", "1.18.11", "1.19.12")) {
            assertTrue(v, NarratorStub.needed(cp("a/b.jar", "com/mojang/text2speech/$v/text2speech-$v.jar")))
        }
    }

    @Test
    fun noLibraryNoStub() {
        assertFalse(NarratorStub.needed(cp("a/b.jar", "minecraft.jar")))
        assertFalse(NarratorStub.needed(emptyList()))
    }

    @Test
    fun stubTakesTheLibraryPlace() {
        val stub = File("/g/runtimes/bridge-app/millida-narrator.jar")
        val classpath = cp("a/b.jar", "com/mojang/text2speech/1.18.11/text2speech-1.18.11.jar", "c/d.jar")
        val swapped = NarratorStub.swap(classpath, stub)
        assertEquals(listOf(classpath[0], stub, classpath[2]), swapped)
        assertFalse(swapped.any { it.name.startsWith("text2speech") })
    }

    @Test
    fun onlyOneStubEvenWithTwoCopies() {
        val stub = File("/g/runtimes/bridge-app/millida-narrator.jar")
        val classpath = cp(
            "com/mojang/text2speech/1.18.11/text2speech-1.18.11.jar",
            "com/mojang/text2speech/1.18.11/text2speech-1.18.11-natives-linux.jar",
            "e/f.jar",
        ) + stub
        assertEquals(listOf(stub, classpath[2]), NarratorStub.swap(classpath, stub))
    }

    @Test
    fun argumentsFollowTheSwap() {
        val stub = File("/g/runtimes/bridge-app/millida-narrator.jar")
        val classpath = cp("a/b.jar", "com/mojang/text2speech/1.18.11/text2speech-1.18.11.jar")
        val args = listOf("-DlegacyClassPath=/g/libraries/a/b.jar:/g/libraries/com/mojang/text2speech/1.18.11/text2speech-1.18.11.jar", "-Xss1M")
        assertEquals(
            listOf("-DlegacyClassPath=/g/libraries/a/b.jar:/g/runtimes/bridge-app/millida-narrator.jar", "-Xss1M"),
            NarratorStub.swapArguments(args, classpath, stub),
        )
    }

    @Test
    fun versionsCompareNumerically() {
        assertEquals(1, NarratorStub.compare("1.18.11", "1.17.9"))
        assertEquals(-1, NarratorStub.compare("1.9.0", "1.17.9"))
        assertEquals(0, NarratorStub.compare("1.17.9", "1.17.9"))
    }
}

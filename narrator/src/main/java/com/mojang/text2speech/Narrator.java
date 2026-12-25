package com.mojang.text2speech;

/**
 * The phone has no speech library (flite): the game's own narrator loads it at
 * start and, where it is missing, ends the game with an InitializeException.
 * This class stands in front of the game's copy on the class path and speaks
 * to nobody. Every method the different game versions call is here, so none
 * of them meets a missing one.
 */
public interface Narrator {
    // The game ships slf4j; the library's own interface carries both of these fields.
    org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(Narrator.class);

    Narrator EMPTY = new Narrator() {
    };

    default void say(String message) {
    }

    default void say(String message, boolean interrupt) {
    }

    default void say(String message, boolean interrupt, float volume) {
    }

    default void clear() {
    }

    default boolean active() {
        return false;
    }

    default boolean isActive() {
        return false;
    }

    default void destroy() {
    }

    /** The game names this type in its catch blocks; it has to exist to link, nothing here throws it. */
    class InitializeException extends Exception {
        public InitializeException(String message) {
            super(message);
        }

        public InitializeException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Present in the library from 1.18; the game may name it. */
    class FatalException extends RuntimeException {
        public FatalException(String message) {
            super(message);
        }
    }

    static Narrator getNarrator() {
        return EMPTY;
    }
}

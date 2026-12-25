package com.safemode.safekeepingforxc2.data.reference

/**
 * Where something falls in the story. The number is what the bundled data stores, so an entry here
 * must never change its number.
 */
enum class StoryChapter(val number: Int, val label: String) {
    ONE(1, "Chapter 1"),
    TWO(2, "Chapter 2"),
    THREE(3, "Chapter 3"),
    FOUR(4, "Chapter 4"),
    FIVE(5, "Chapter 5"),
    SIX(6, "Chapter 6"),
    SEVEN(7, "Chapter 7"),
    EIGHT(8, "Chapter 8"),
    NINE(9, "Chapter 9"),
    TEN(10, "Final Chapter"),
    AFTER_STORY(11, "After the story");

    companion object {
        /** The heading for entries whose data names no chapter. */
        const val UNKNOWN_LABEL = "Chapter not listed"

        fun of(number: Int?): StoryChapter? = entries.firstOrNull { it.number == number }
    }
}

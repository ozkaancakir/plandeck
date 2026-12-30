package com.ozkancakir.plandeck.domain

/** The estimation deck, in ascending order. [id] is the stable value used for storage. */
enum class EstimateCard(val id: String, val points: Int?) {
    Zero("0", 0),
    One("1", 1),
    Two("2", 2),
    Three("3", 3),
    Five("5", 5),
    Eight("8", 8),
    Thirteen("13", 13),
    TwentyOne("21", 21),
    ThirtyFour("34", 34),
    FiftyFive("55", 55),
    EightyNine("89", 89),
    OneHundredFortyFour("144", 144),

    /** The voter does not understand the story well enough. */
    Question("question", null),

    /** The voter thinks the story is too big to estimate. */
    Infinity("infinity", null),

    /** The voter needs a break. */
    Coffee("coffee", null)
    ;

    val isNumeric: Boolean get() = points != null

    companion object {
        val numeric: List<EstimateCard> = entries.filter { it.isNumeric }

        fun fromId(id: String?): EstimateCard? = entries.find { it.id == id }
    }
}

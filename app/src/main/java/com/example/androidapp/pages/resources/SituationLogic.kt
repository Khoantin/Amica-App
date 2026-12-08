package com.example.androidapp.pages.resources

/**
 * What would help most right now, as chosen on this phone. Kept only in
 * SituationRepository (encrypted, local); never sent to Firebase.
 * [resourceNeed] is the Resources "need" it suggests; legal help and children's
 * safety have no category of their own yet, so they suggest GENERAL.
 */
enum class SituationNeed(val label: String, val resourceNeed: String?) {
    SAFE_PLACE("Somewhere safe to stay", "HOUSING"),
    SOMEONE_TO_TALK_TO("Someone to talk to", "CONVERSATION"),
    LEGAL_HELP("Legal help", "GENERAL"),
    ESSENTIALS("Money, food or essentials", "ESSENTIALS"),
    CHILDRENS_SAFETY("Children's safety", "GENERAL"),
    RATHER_NOT_SAY("I'd rather not say", null)
}

const val SITUATION_PRIVACY_NOTE = "Optional. Stays on this phone. Helps us show the right services."

/** Pure rules, tested on the JVM. */
object SituationLogic {
    /** Ticks or unticks [chip]. "I'd rather not say" and the other answers exclude each other. */
    fun toggle(current: Set<SituationNeed>, chip: SituationNeed): Set<SituationNeed> = when {
        chip in current -> current - chip
        chip == SituationNeed.RATHER_NOT_SAY -> setOf(chip)
        else -> current - SituationNeed.RATHER_NOT_SAY + chip
    }

    /** The resource needs to suggest; empty means no suggestion. */
    fun resourceNeeds(chips: Set<SituationNeed>): Set<String> =
        chips.mapNotNull { it.resourceNeed }.toSet()

    /** Suggested items first, otherwise in their existing order. */
    fun <T> rank(items: List<T>, needs: Set<String>, needOf: (T) -> String): List<T> =
        items.sortedBy { needOf(it) !in needs }

    /** Stored form: enum names. Names this version doesn't know are dropped. */
    fun encode(chips: Set<SituationNeed>): List<String> = chips.map { it.name }.sorted()

    fun decode(names: List<String>): Set<SituationNeed> =
        names.mapNotNull { name -> SituationNeed.entries.firstOrNull { it.name == name } }.toSet()
}

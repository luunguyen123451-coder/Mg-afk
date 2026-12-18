package com.mgafk.app.data.model

import kotlinx.serialization.Serializable

/**
 * Auto-harvest rules: a mature crop (size 100) is harvested only when it also matches the
 * mutation filter and, optionally, the species filter. Ported from the secondary repo and
 * wired into [com.mgafk.app.ui.actions.GardenActions].
 */
@Serializable
data class AutoHarvestConfig(
    /** Master switch. Off by default: nothing is harvested without the player asking. */
    val enabled: Boolean = false,

    /** Mutation filter applied on top of maturity. */
    val mutationCondition: MutationCondition = MutationCondition.ANY,

    /** Exact mutation name required when [mutationCondition] is [MutationCondition.SPECIFIC], e.g. "Rainbow", "Gold". */
    val requiredMutation: String = "",

    /** Only harvest crops of this species. Blank = every species. */
    val speciesFilter: String = "",
) {
    enum class MutationCondition {
        /** No mutation required. */
        NONE,
        /** At least one mutation. */
        ANY,
        /** A specific mutation (see [requiredMutation]). */
        SPECIFIC,
    }
}

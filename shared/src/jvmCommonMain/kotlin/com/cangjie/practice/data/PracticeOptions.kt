package com.cangjie.practice.data

/** Snapshot once before starting a background query, including a timed refill. */
data class PracticeOptions(
    val region: Region = Region.HK,
    val includeVariants: Boolean = false,
    val includeSimplified: Boolean = false,
    val includeHistorical: Boolean = false,
    val frequentSchoolOnly: Boolean = true
) {
    fun allows(cp: Int) = RegionalForms.allows(
        cp, region, includeVariants, includeSimplified, includeHistorical
    )

    internal fun regionalPool(scope: Scope, hongKongSchool: () -> IntArray): IntArray {
        val ranked = RegionalFrequency.ranked(region)
        val base = when (scope) {
            Scope.COMMON -> ranked.subList(0, 1000)
            Scope.COMMON2 -> ranked.subList(1000, 2000)
            Scope.LESS -> ranked.subList(2000, 3000)
            else -> {
                require(scope.group == ScopeGroup.SCHOOL)
                val school = if (region == Region.HK) {
                    // 棄 occurs twice in the original 1–4 data after merging 弃 and 棄.
                    val hk = RegionalForms.hongKongSchool(hongKongSchool()).asList()
                    if (scope == Scope.P34) hk.filterNot { it == '棄'.code } else hk
                } else {
                    val tw = RegionalFrequency.taiwanPrimary
                    when (scope) {
                        Scope.P12 -> tw.subList(0, 1000)
                        Scope.P34 -> tw.subList(1000, 1800)
                        Scope.P56 -> tw.subList(1800, 2700)
                        else -> tw
                    }
                }
                val limit = scope.schoolRankLimit(frequentSchoolOnly)
                if (limit == null) school else {
                    val inSchool = school.toHashSet()
                    ranked.take(limit).filter { it in inSchool }
                }
            }
        }
        return RegionalForms.expand(base.toIntArray(), region, includeVariants, includeSimplified, includeHistorical)
    }
}

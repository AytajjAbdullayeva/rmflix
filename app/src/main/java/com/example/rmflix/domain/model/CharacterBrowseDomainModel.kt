package com.example.rmflix.domain.model

internal enum class CharacterFilterDomainModel { All, Alive, Dead }

internal enum class CharacterOrderDomainModel { AliveFirst, DeadFirst }

@ConsistentCopyVisibility
internal data class CharacterBrowseDomainModel private constructor(
    val name: String?,
    private val groups: List<CharacterStatusDomainModel>
) {
    constructor(query: String, filter: CharacterFilterDomainModel, order: CharacterOrderDomainModel) : this(
        name = query.trim().ifEmpty { null },
        groups = when (filter) {
            CharacterFilterDomainModel.Alive -> listOf(CharacterStatusDomainModel.Alive)
            CharacterFilterDomainModel.Dead -> listOf(CharacterStatusDomainModel.Dead)
            CharacterFilterDomainModel.All -> when (order) {
                CharacterOrderDomainModel.AliveFirst -> listOf(
                    CharacterStatusDomainModel.Alive, CharacterStatusDomainModel.Dead, CharacterStatusDomainModel.Unknown
                )
                CharacterOrderDomainModel.DeadFirst -> listOf(
                    CharacterStatusDomainModel.Dead, CharacterStatusDomainModel.Alive, CharacterStatusDomainModel.Unknown
                )
            }
        }
    )

    val firstCursor get() = CharacterPageCursorDomainModel(name = name, status = groups.first())

    fun nextGroup(cursor: CharacterPageCursorDomainModel): CharacterPageCursorDomainModel? {
        val currentGroup = groups.indexOf(cursor.status)
        if (currentGroup < 0) return null
        return groups.getOrNull(currentGroup + 1)?.let { CharacterPageCursorDomainModel(name = name, status = it) }
    }
}

package com.glyphdraft.core

/** One model of an online service that the user can choose for a step (reading or translating). */
data class OnlineModel(
    /** As the provider calls it; kept in the settings, so it never changes. */
    val id: String,
    val name: String,
    /** What the user should know when choosing it for this step; null for nothing. */
    val note: ServiceFact? = null,
)

/** The models an online service offers for one step: the [default] and the [others]. */
data class OnlineModels(
    val default: OnlineModel,
    val others: List<OnlineModel> = emptyList(),
) {
    /** In the order the user sees them, the default first. */
    val all: List<OnlineModel> get() = listOf(default) + others

    /** The model with [id]; the [default] when there is none or this service does not offer it. */
    fun chosen(id: String?): OnlineModel = all.firstOrNull { it.id == id } ?: default
}

/** An engine of its own for each of the [models], so that the engine interfaces know nothing of the choice. */
class ModelEngines<E>(
    private val models: OnlineModels,
    engineOf: (OnlineModel) -> E,
) {
    private val engines: Map<String, E> = models.all.associate { it.id to engineOf(it) }

    /** The engine of the model with [id], or of the default model as in [OnlineModels.chosen]. */
    fun of(id: String?): E = engines.getValue(models.chosen(id).id)
}

/** What the next step goes online with: the id of the service and the id of the chosen model, null for its default. */
data class OnlineChoice(
    val service: String,
    val model: String? = null,
)

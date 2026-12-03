package github.xzynine.superislandui.support

object DiffSystem {
    data class State(
        val title: String?,
        val text: String?,
        val paramV2Raw: String?,
        val pics: Map<String, String>,
    )
}

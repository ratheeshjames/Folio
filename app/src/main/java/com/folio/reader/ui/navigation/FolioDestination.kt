package com.folio.reader.ui.navigation

import com.folio.reader.domain.model.SmartFilter

/**
 * Strongly typed navigation destination hierarchy for Folio.
 */
sealed interface FolioDestination {

    /**
     * Top-level bottom navigation tab projections inside the Vault shell.
     */
    sealed interface VaultTab : FolioDestination {
        val route: String
        val label: String
        val impliedFilter: SmartFilter?

        data object All : VaultTab {
            override val route: String = "vault_all"
            override val label: String = "Vault"
            override val impliedFilter: SmartFilter = SmartFilter.ALL
        }

        data object InProgress : VaultTab {
            override val route: String = "vault_reading"
            override val label: String = "Reading"
            override val impliedFilter: SmartFilter = SmartFilter.IN_PROGRESS
        }

        data object Favorites : VaultTab {
            override val route: String = "vault_favorites"
            override val label: String = "Favorites"
            override val impliedFilter: SmartFilter = SmartFilter.FAVORITES
        }

        data object Notes : VaultTab {
            override val route: String = "vault_notes"
            override val label: String = "Notes"
            override val impliedFilter: SmartFilter? = null
        }

        companion object {
            val entries: List<VaultTab> = listOf(All, InProgress, Favorites, Notes)
        }
    }

    data class Reader(val documentId: String) : FolioDestination

    data class Editor(val documentId: String? = null) : FolioDestination
}

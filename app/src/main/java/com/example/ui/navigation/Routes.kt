package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Lock : AppRoute
    @Serializable data object Dashboard : AppRoute
    @Serializable data object GeneralLedger : AppRoute
    @Serializable data object JournalBook : AppRoute
    @Serializable data object Accounts : AppRoute
    @Serializable data object Parties : AppRoute
    @Serializable data object DebtorsCreditors : AppRoute
    @Serializable data object Cheques : AppRoute
    @Serializable data object Invoices : AppRoute
    @Serializable data object Transactions : AppRoute
    @Serializable data object Reports : AppRoute
    @Serializable data object Assistant : AppRoute
    @Serializable data object Settings : AppRoute
}

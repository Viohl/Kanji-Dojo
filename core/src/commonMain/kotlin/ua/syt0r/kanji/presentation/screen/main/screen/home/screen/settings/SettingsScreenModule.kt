package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings

import org.koin.core.qualifier.qualifier
import org.koin.dsl.module
import ua.syt0r.kanji.presentation.multiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.DefaultHomeTabSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.ThemeSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.ExpandNotesSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.VaryTypefaceSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.AskedReadingKindSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.OnReadingsKatakanaSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.TypedRecallKnownSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.NarrowOptionsSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.PitchAccentSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.DayStartSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.DailyTargetSettingItem
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items.SentenceNewPerDaySettingItem

val defaultSettingItemsQualifier = qualifier("default_setting_items")
val settingItemsQualifier = qualifier("setting_items")

val settingsScreenModule = module {

    multiplatformViewModel<SettingsScreenContract.ViewModel> {
        SettingsScreenViewModel(
            coroutineScope = it.component1(),
            defaultSettingItems = get(defaultSettingItemsQualifier),
            customSettingItems = get(settingItemsQualifier)
        )
    }

    factory(defaultSettingItemsQualifier) {
        listOf(
            ThemeSettingItem(themeManager = get()),
            DefaultHomeTabSettingItem(appPreferences = get()),
            DayStartSettingItem(appPreferences = get()),
            DailyTargetSettingItem(appPreferences = get()),
            SentenceNewPerDaySettingItem(appPreferences = get()),
            VaryTypefaceSettingItem(practicePreferences = get()),
            OnReadingsKatakanaSettingItem(practicePreferences = get()),
            AskedReadingKindSettingItem(practicePreferences = get()),
            TypedRecallKnownSettingItem(practicePreferences = get()),
            NarrowOptionsSettingItem(practicePreferences = get()),
            ExpandNotesSettingItem(practicePreferences = get()),
            PitchAccentSettingItem(practicePreferences = get())
        )
    }

    factory(settingItemsQualifier) { listOf<SettingsScreenContract.ListItem>() }

}
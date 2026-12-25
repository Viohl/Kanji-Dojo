data class Asset(
    val fileName: String,
    val url: String?
)

data class AssetLocation(
    val expectedAssets: List<Asset>
)

object AppAssets {

    const val AppDataDatabaseVersion = 15
    const val AppDataAssetFileName = "kanji-dojo-data-base-v$AppDataDatabaseVersion.sql"

    val kanaVoiceOpus = Asset(
        fileName = "ja-JP-Neural2-B.opus",
        url = "https://github.com/syt0r/Kanji-Dojo-Data/releases/download/voice-v1/ja-JP-Neural2-B.opus"
    )

    val kanaVoiceWav = Asset(
        fileName = "ja-JP-Neural2-B.wav",
        url = "https://github.com/syt0r/Kanji-Dojo-Data/releases/download/voice-v1/ja-JP-Neural2-B.wav"
    )

    /**
     * Files the fork keeps in commonMain's composeResources/files, in git. Listed so that preparing
     * the assets, which deletes any file it doesn't expect, leaves them alone.
     */
    private val forkFiles = listOf(
        "OFL-KleeOne.txt",
        "OFL-NotoSerifJP.txt",
        "accents.txt.gz",
        "component-names.txt",
        "component-sounds.txt",
        "lookalike-kanji.txt",
        "lookalike-shapes.txt"
    )

    val CommonAssetsLocation = AssetLocation(
        expectedAssets = listOf(
            Asset(
                fileName = AppDataAssetFileName,
                url = "https://github.com/syt0r/Kanji-Dojo-Data/releases/download/v15.0/kanji-dojo-data-base-v15.sql"
            ),
            Asset(
                fileName = "text_analysis_preview.json",
                url = null
            )
        ) + forkFiles.map { Asset(fileName = it, url = null) }
    )

    val AndroidAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceOpus)
    )

    val DesktopAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceWav)
    )

    val IosAssetsLocation = AssetLocation(
        expectedAssets = listOf(kanaVoiceWav)
    )

}

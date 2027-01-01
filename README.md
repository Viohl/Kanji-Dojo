<div align="center">

  <img src="preview_assets//inkscape_icon.svg" height=120 style="border-radius: 20px;">

  # Kanji Dojo, a personal fork

</div>

An Android app for learning to read and write Japanese. It's a modified version of [Kanji Dojo](https://github.com/syt0r/Kanji-Dojo) by Yaroslav Shuliak, whose own project is now archived. It isn't connected with the original, though it still has its name and icon.

I changed it to suit how I study and put it here in case someone finds it useful. The finished app is under [Releases](https://github.com/Viohl/Kanji-Dojo/releases), or you can build it yourself. There is no support, and some of it is made for my own setup.

<p>
<img src="docs/screenshots/reading-question.png" width="24%" alt="A reading question that says it wants the on reading, with a button for your own note as a hint"/>
<img src="docs/screenshots/reading-answer.png" width="24%" alt="The answered card, with the parts of each kanji named and an example sentence"/>
<img src="docs/screenshots/card-sides.png" width="24%" alt="Choosing what the front and back of a flashcard show"/>
<img src="docs/screenshots/search.png" width="24%" alt="Searching the dictionary for eat"/>
</p>

## What's different
- Reading practice asks every part of a word, with believable wrong answers, or by typing
- It says whether an on or a kun reading is wanted, and can show your own note as a hint
- Each part of a kanji has a name, and the part that gives its sound is marked
- New practice modes: meaning quiz, reverse quiz, graded sentences and a mixed review of everything due
- You choose what each side of a word card shows
- Audio, pitch accent and example sentences on answered cards
- One dictionary search for kanji, kana, romaji and English
- Text analysis works on the device, without an account
- Notes, daily backups, a home-screen widget and a reworked stats screen

[CHANGES.md](CHANGES.md) has the full list. "Ask Claude", and the notes, practice sets and word suggestions that come from Claude, only matter if you set up the folder described in [docs/NOTES-FOLDER.md](docs/NOTES-FOLDER.md).

## Building it
Only the Android F-Droid debug build is used and tested. You need JDK 17 and the Android SDK.

```
./gradlew :app:assembleFdroidDebug
```

The app lands in `app/build/outputs/apk/fdroid/debug/`. It installs beside the original app, as `ua.syt0r.kanji.fdroid.dev`. The iOS and desktop code is the original's and hasn't been kept up.

## Credits
* **KanjiVG**</br>
  Provides writing strokes, radicals information </br>
  License: Creative Commons Attribution-Share Alike 3.0</br>
  Link: https://kanjivg.tagaini.net/
* **Kanji Dic**</br>
  Provides characters info, such as meanings, readings and classifications </br>
  License: Creative Commons Attribution-Share Alike 3.0</br>
  Link: http://www.edrdg.org/wiki/index.php/KANJIDIC_Project
* **Tanos by Jonathan Waller**</br>
  Provides JLPT classification for kanji </br>
  License: Creative Commons BY</br>
  Link: http://www.tanos.co.uk/jlpt/
* **JMDict**</br>
  Japanese-Multilingual dictionary, provides expressions </br>
  License: Creative Commons Attribution-Share Alike 4.0</br>
  Link: https://www.edrdg.org/jmdict/j_jmdict.html
* **JmdictFurigana**</br>
  Open-source furigana resource to complement the EDICT/Jmdict and ENAMDICT/Jmnedict dictionary files </br>
  License: Creative Commons Attribution-Share Alike 4.0</br>
  Link: https://github.com/Doublevil/JmdictFurigana
* **Frequency list by Leeds university**</br>
  Words ranking by frequency of usage in internet </br>
  License: Creative Commons BY</br>
  Link: http://corpus.leeds.ac.uk/list.html
* **yomichan-jlpt-vocab**</br>
  This meta dictionary adds JLPT-level tags to words in Yomichan. Provides associations between JLPT words from Tanos and JMDict</br>
  License: Creative Commons Attribution-Share Alike 4.0</br>
  Link: https://github.com/stephenmk/yomichan-jlpt-vocab</br>
* **More data added in this fork**</br>
  Listed with sources and licences in [CHANGES.md](CHANGES.md#dependencies-and-bundled-data)

## Licence
> (c) 2022-2023 Yaroslav Shuliak
>
> Modified in 2026, as listed in CHANGES.md
> 
> This is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
> 
> This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
> 
> You should have received a copy of the GNU General Public License along with this app. If not, see https://www.gnu.org/licenses/.

package com.rus07.app.ui.screens.caselab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.NativeLanguageMode
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.ui.components.BgContrastBanner
import com.rus07.app.ui.components.LevelBadge
import com.rus07.app.ui.components.TileShape
import com.rus07.app.ui.theme.RusColors
import com.rus07.app.ui.util.RussianText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

data class CaseRow(
    val caseName: String,
    val question: String,
    val singular: String,
    val plural: String
)

data class NounDeclension(
    val lemma: String,
    val en: String,
    val bg: String,
    val tag: String,
    val rows: List<CaseRow>
)

data class VerbPairTable(
    val impf: String,
    val pf: String,
    val en: String,
    val bg: String,
    val level: String,
    val presentForms: List<Pair<String, String>>,
    val futurePfForms: List<Pair<String, String>>,
    val pastImpf: String,
    val pastPf: String,
    val imperative: String
)

data class LabDrillItem(
    val level: String,
    val sentence: String,
    val completedSentence: String,
    val options: List<String>,
    val correct: String,
    val explanation: String
)

val NounDeclensions: List<NounDeclension> = listOf(
    NounDeclension(
        lemma = "стол", en = "table", bg = "маса", tag = "Masculine · Inanimate",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "стол", "столы́"),
            CaseRow("Genitive (Р)", "кого? чего?", "стола́", "столо́в"),
            CaseRow("Dative (Д)", "кому? чему?", "столу́", "стола́м"),
            CaseRow("Accusative (В)", "кого? что?", "стол", "столы́"),
            CaseRow("Instrumental (Т)", "кем? чем?", "столо́м", "стола́ми"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о столе́", "о стола́х")
        )
    ),
    NounDeclension(
        lemma = "друг", en = "friend", bg = "приятел", tag = "Masculine · Animate (irreg. pl.)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "друг", "друзья́"),
            CaseRow("Genitive (Р)", "кого? чего?", "дру́га", "друзе́й"),
            CaseRow("Dative (Д)", "кому? чему?", "дру́гу", "друзья́м"),
            CaseRow("Accusative (В)", "кого? что?", "дру́га", "друзе́й"),
            CaseRow("Instrumental (Т)", "кем? чем?", "дру́гом", "друзья́ми"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о дру́ге", "о друзья́х")
        )
    ),
    NounDeclension(
        lemma = "кни́га", en = "book", bg = "книга", tag = "Feminine (-а)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "кни́га", "кни́ги"),
            CaseRow("Genitive (Р)", "кого? чего?", "кни́ги", "книг"),
            CaseRow("Dative (Д)", "кому? чему?", "кни́ге", "кни́гам"),
            CaseRow("Accusative (В)", "кого? что?", "кни́гу", "кни́ги"),
            CaseRow("Instrumental (Т)", "кем? чем?", "кни́гой", "кни́гами"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о кни́ге", "о кни́гах")
        )
    ),
    NounDeclension(
        lemma = "дверь", en = "door", bg = "врата", tag = "Feminine (-ь, 3rd decl.)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "дверь", "две́ри"),
            CaseRow("Genitive (Р)", "кого? чего?", "две́ри", "двере́й"),
            CaseRow("Dative (Д)", "кому? чему?", "две́ри", "дверя́м"),
            CaseRow("Accusative (В)", "кого? что?", "дверь", "две́ри"),
            CaseRow("Instrumental (Т)", "кем? чем?", "две́рью", "дверя́ми"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о две́ри", "о дверя́х")
        )
    ),
    NounDeclension(
        lemma = "окно́", en = "window", bg = "прозорец", tag = "Neuter (-о)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "окно́", "о́кна"),
            CaseRow("Genitive (Р)", "кого? чего?", "окна́", "о́кон"),
            CaseRow("Dative (Д)", "кому? чему?", "окну́", "о́кнам"),
            CaseRow("Accusative (В)", "кого? что?", "окно́", "о́кна"),
            CaseRow("Instrumental (Т)", "кем? чем?", "окно́м", "о́кнами"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "об окне́", "об о́кнах")
        )
    ),
    NounDeclension(
        lemma = "вре́мя", en = "time", bg = "време", tag = "Neuter (-мя, irregular)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "вре́мя", "времена́"),
            CaseRow("Genitive (Р)", "кого? чего?", "вре́мени", "времён"),
            CaseRow("Dative (Д)", "кому? чему?", "вре́мени", "времена́м"),
            CaseRow("Accusative (В)", "кого? что?", "вре́мя", "времена́"),
            CaseRow("Instrumental (Т)", "кем? чем?", "вре́менем", "времена́ми"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о вре́мени", "о времена́х")
        )
    ),
    NounDeclension(
        lemma = "музе́й", en = "museum", bg = "музей", tag = "Masculine (-й)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "музе́й", "музе́и"),
            CaseRow("Genitive (Р)", "кого? чего?", "музе́я", "музе́ев"),
            CaseRow("Dative (Д)", "кому? чему?", "музе́ю", "музе́ям"),
            CaseRow("Accusative (В)", "кого? что?", "музе́й", "музе́и"),
            CaseRow("Instrumental (Т)", "кем? чем?", "музе́ем", "музе́ями"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о музе́е", "о музе́ях")
        )
    ),
    NounDeclension(
        lemma = "челове́к", en = "person", bg = "човек", tag = "Masculine · Suppletive plural",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "челове́к", "лю́ди"),
            CaseRow("Genitive (Р)", "кого? чего?", "челове́ка", "люде́й"),
            CaseRow("Dative (Д)", "кому? чему?", "челове́ку", "лю́дям"),
            CaseRow("Accusative (В)", "кого? что?", "челове́ка", "люде́й"),
            CaseRow("Instrumental (Т)", "кем? чем?", "челове́ком", "людьми́"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о челове́ке", "о лю́дях")
        )
    ),
    NounDeclension(
        lemma = "Росси́я", en = "Russia", bg = "Русия", tag = "Feminine (-ия)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "Росси́я", "—"),
            CaseRow("Genitive (Р)", "кого? чего?", "Росси́и", "—"),
            CaseRow("Dative (Д)", "кому? чему?", "Росси́и", "—"),
            CaseRow("Accusative (В)", "кого? что?", "Росси́ю", "—"),
            CaseRow("Instrumental (Т)", "кем? чем?", "Росси́ей", "—"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о Росси́и", "—")
        )
    ),
    NounDeclension(
        lemma = "путь", en = "path / way", bg = "път", tag = "Masculine (-ь, unique)",
        rows = listOf(
            CaseRow("Nominative (И)", "кто? что?", "путь", "пути́"),
            CaseRow("Genitive (Р)", "кого? чего?", "пути́", "путе́й"),
            CaseRow("Dative (Д)", "кому? чему?", "пути́", "путя́м"),
            CaseRow("Accusative (В)", "кого? что?", "путь", "пути́"),
            CaseRow("Instrumental (Т)", "кем? чем?", "путём", "путя́ми"),
            CaseRow("Prepositional (П)", "о ком? о чём?", "о пути́", "о путя́х")
        )
    )
)

val VerbPairTables: List<VerbPairTable> = listOf(
    VerbPairTable(
        impf = "чита́ть", pf = "прочита́ть", en = "to read", bg = "чета / прочета", level = "A1",
        presentForms = listOf("я" to "чита́ю", "ты" to "чита́ешь", "он/она́" to "чита́ет", "мы" to "чита́ем", "вы" to "чита́ете", "они́" to "чита́ют"),
        futurePfForms = listOf("я" to "прочита́ю", "ты" to "прочита́ешь", "он/она́" to "прочита́ет", "мы" to "прочита́ем", "вы" to "прочита́ете", "они́" to "прочита́ют"),
        pastImpf = "чита́л / чита́ла / чита́ли", pastPf = "прочита́л / прочита́ла / прочита́ли", imperative = "чита́й(те) / прочита́й(те)"
    ),
    VerbPairTable(
        impf = "говори́ть", pf = "сказа́ть", en = "to speak / say", bg = "говоря / кажа", level = "A1",
        presentForms = listOf("я" to "говорю́", "ты" to "говори́шь", "он/она́" to "говори́т", "мы" to "говори́м", "вы" to "говори́те", "они́" to "говоря́т"),
        futurePfForms = listOf("я" to "скажу́", "ты" to "ска́жешь", "он/она́" to "ска́жет", "мы" to "ска́жем", "вы" to "ска́жете", "они́" to "ска́жут"),
        pastImpf = "говори́л / говори́ла / говори́ли", pastPf = "сказа́л / сказа́ла / сказа́ли", imperative = "говори́(те) / скажи́(те)"
    ),
    VerbPairTable(
        impf = "писа́ть", pf = "написа́ть", en = "to write", bg = "пиша / напиша", level = "A2",
        presentForms = listOf("я" to "пишу́", "ты" to "пи́шешь", "он/она́" to "пи́шет", "мы" to "пи́шем", "вы" to "пи́шете", "они́" to "пи́шут"),
        futurePfForms = listOf("я" to "напишу́", "ты" to "напи́шешь", "он/она́" to "напи́шет", "мы" to "напи́шем", "вы" to "напи́шете", "они́" to "напи́шут"),
        pastImpf = "писа́л / писа́ла / писа́ли", pastPf = "написа́л / написа́ла / написа́ли", imperative = "пиши́(те) / напиши́(те)"
    ),
    VerbPairTable(
        impf = "идти́", pf = "пойти́", en = "to go (on foot)", bg = "вървя / тръгна", level = "A2",
        presentForms = listOf("я" to "иду́", "ты" to "идёшь", "он/она́" to "идёт", "мы" to "идём", "вы" to "идёте", "они́" to "иду́т"),
        futurePfForms = listOf("я" to "пойду́", "ты" to "пойдёшь", "он/она́" to "пойдёт", "мы" to "пойдём", "вы" to "пойдёте", "они́" to "пойду́т"),
        pastImpf = "шёл / шла / шли", pastPf = "пошёл / пошла́ / пошли́", imperative = "иди́(те) / пойди́(те)"
    ),
    VerbPairTable(
        impf = "брать", pf = "взять", en = "to take", bg = "вземам / взема", level = "B1",
        presentForms = listOf("я" to "беру́", "ты" to "берёшь", "он/она́" to "берёт", "мы" to "берём", "вы" to "берёте", "они́" to "беру́т"),
        futurePfForms = listOf("я" to "возьму́", "ты" to "возьмёшь", "он/она́" to "возьмёт", "мы" to "возьмём", "вы" to "возьмёте", "они́" to "возьму́т"),
        pastImpf = "брал / брала́ / бра́ли", pastPf = "взял / взяла́ / взя́ли", imperative = "бери́(те) / возьми́(те)"
    ),
    VerbPairTable(
        impf = "понима́ть", pf = "поня́ть", en = "to understand", bg = "разбирам / разбера", level = "B1",
        presentForms = listOf("я" to "понима́ю", "ты" to "понима́ешь", "он/она́" to "понима́ет", "мы" to "понима́ем", "вы" to "понима́ете", "они́" to "понима́ют"),
        futurePfForms = listOf("я" to "пойму́", "ты" to "поймёшь", "он/она́" to "поймёт", "мы" to "поймём", "вы" to "поймёте", "они́" to "пойму́т"),
        pastImpf = "понима́л / понима́ла / понима́ли", pastPf = "по́нял / поняла́ / по́няли", imperative = "понима́й(те) / пойми́(те)"
    ),
    VerbPairTable(
        impf = "дава́ть", pf = "дать", en = "to give", bg = "давам / дам", level = "B1",
        presentForms = listOf("я" to "даю́", "ты" to "даёшь", "он/она́" to "даёт", "мы" to "даём", "вы" to "даёте", "они́" to "даю́т"),
        futurePfForms = listOf("я" to "дам", "ты" to "дашь", "он/она́" to "даст", "мы" to "дади́м", "вы" to "дади́те", "они́" to "даду́т"),
        pastImpf = "дава́л / дава́ла / дава́ли", pastPf = "дал / дала́ / да́ли", imperative = "дава́й(те) / дай(те)"
    ),
    VerbPairTable(
        impf = "мочь", pf = "смочь", en = "can / be able", bg = "мога / успея", level = "B2",
        presentForms = listOf("я" to "могу́", "ты" to "мо́жешь", "он/она́" to "мо́жет", "мы" to "мо́жем", "вы" to "мо́жете", "они́" to "мо́гут"),
        futurePfForms = listOf("я" to "смогу́", "ты" to "смо́жешь", "он/она́" to "смо́жет", "мы" to "смо́жем", "вы" to "смо́жете", "они́" to "смо́гут"),
        pastImpf = "мог / могла́ / могли́", pastPf = "смог / смогла́ / смогли́", imperative = "—"
    ),
    VerbPairTable(
        impf = "достига́ть", pf = "дости́чь", en = "to achieve / reach", bg = "постигам / постигна", level = "C1",
        presentForms = listOf("я" to "достига́ю", "ты" to "достига́ешь", "он/она́" to "достига́ет", "мы" to "достига́ем", "вы" to "достига́ете", "они́" to "достига́ют"),
        futurePfForms = listOf("я" to "дости́гну", "ты" to "дости́гнешь", "он/она́" to "дости́гнет", "мы" to "дости́гнем", "вы" to "дости́гнете", "они́" to "дости́гнут"),
        pastImpf = "достига́л / достига́ла", pastPf = "дости́г / дости́гла / дости́гли", imperative = "достига́й(те) / дости́гни(те)"
    )
)

val LabDrillItems: List<LabDrillItem> = listOf(
    LabDrillItem("A2", "У меня́ нет ___ (вре́мя).", "У меня нет времени.", listOf("вре́мя", "вре́мени", "вре́менем", "времена́"), "вре́мени", "После «нет» всегда́ идёт Роди́тельный паде́ж (Genitive after нет): вре́мя → вре́мени."),
    LabDrillItem("A2", "Я иду́ в кино́ с ___ (друг).", "Я иду в кино с другом.", listOf("дру́га", "дру́гу", "дру́гом", "о дру́ге"), "дру́гом", "Предло́г «с» (with someone) тре́бует Твори́тельного падежа́ (Instrumental): друг → дру́гом."),
    LabDrillItem("A2", "Она́ чита́ет интере́сную ___ (кни́га).", "Она читает интересную книгу.", listOf("кни́га", "кни́ги", "кни́ге", "кни́гу"), "кни́гу", "Прямо́е дополне́ние (Accusative) для ж.р. на -а: кни́га → кни́гу."),
    LabDrillItem("B1", "Я даю́ э́тот докуме́нт ___ (колле́га).", "Я даю этот документ коллеге.", listOf("колле́га", "колле́гу", "колле́ге", "колле́гой"), "колле́ге", "Получа́тель де́йствия (Indirect object) — Да́тельный паде́ж (Dative): колле́га → колле́ге."),
    LabDrillItem("B1", "В про́шлом году́ мы ___ в Петербу́рг.", "В прошлом году мы ездили в Петербург.", listOf("е́дем", "е́здили", "е́хали", "пое́дем"), "е́здили", "Пое́здка туда́ и обра́тно в про́шлом (completed round trip) — е́здили."),
    LabDrillItem("B1", "Вчера́ я наконе́ц ___ э́ту кни́гу до конца́.", "Вчера я наконец прочитал эту книгу до конца.", listOf("чита́л", "прочита́л", "чита́ю", "бу́ду чита́ть"), "прочита́л", "Завершённый результа́т («до конца́») тре́бует соверше́нного ви́да (Perfective): прочита́л."),
    LabDrillItem("B2", "В го́роде мно́го краси́вых ___ (зда́ние).", "В городе много красивых зданий.", listOf("зда́ний", "зда́ния", "зда́ниям", "зда́ниями"), "зда́ний", "После «мно́го» идёт Роди́тельный паде́ж мн.ч. (Genitive plural): зда́ние → зда́ний."),
    LabDrillItem("B2", "___ рабо́ту, мы вы́шли на прогу́лку.", "Закончив работу, мы вышли на прогулку.", listOf("Зака́нчивая", "Зако́нчив", "Зако́нченный", "Зака́нчивать"), "Зако́нчив", "Предше́ствующее завершённое де́йствие передаётся дееприча́стием сов. ви́да (Perfective gerund): зако́нчив."),
    LabDrillItem("B2", "Догово́р уже́ ___ обе́ими сторона́ми.", "Договор уже подписан обеими сторонами.", listOf("подписа́л", "подпи́сан", "подпи́сывая", "подписа́вший"), "подпи́сан", "Краткое страда́тельное прича́стие (Short passive participle) выража́ет результа́т: подпи́сан."),
    LabDrillItem("C1", "Вопреки́ ___ (ожида́ния), прое́кт окупи́лся за год.", "Вопреки ожиданиям, проект окупился за год.", listOf("ожида́ний", "ожида́ниями", "ожида́ниям", "ожида́ниях"), "ожида́ниям", "Предло́г «вопреки́» (contrary to) ВСЕГДА́ управля́ет Да́тельным падежо́м (Dative): ожида́ния → ожида́ниям."),
    LabDrillItem("C1", "Отчёт подлежи́т ___ (рассмотре́ние) до пя́тницы.", "Отчёт подлежит рассмотрению до пятницы.", listOf("рассмотре́ния", "рассмотре́нию", "рассмотре́нием", "рассмотре́нии"), "рассмотре́нию", "Официа́льный глаго́л «подлежа́ть» (be subject to) тре́бует Да́тельного падежа́: рассмотре́нию."),
    LabDrillItem("C1", "Мы ___ масшта́б э́той зада́чи.", "Мы недооценили масштаб этой задачи.", listOf("переоцени́ли", "недооцени́ли", "оце́нивая", "оцени́ть"), "недооцени́ли", "Приста́вка недо- означа́ет «недоста́точно» (underestimate): недооцени́ли.")
)

@HiltViewModel
class CaseLabViewModel @Inject constructor(
    private val audio: AudioEngine,
    private val progressRepo: UserProgressRepository
) : ViewModel() {
    val playingText: StateFlow<String?> = audio.playingText
    val progress = progressRepo.progress

    fun speak(text: String) = audio.togglePlay(text)
    fun stopAudio() = audio.stop()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseLabScreen(
    onBack: () -> Unit,
    vm: CaseLabViewModel = hiltViewModel()
) {
    val playingText by vm.playingText.collectAsState()
    val progress by vm.progress.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedNounIdx by rememberSaveable { mutableIntStateOf(0) }
    var selectedVerbIdx by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose { vm.stopAudio() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Case & Verb Lab") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("6 Cases") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Verbs") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Drill") })
            }

            when (selectedTab) {
                0 -> CasesTab(
                    selectedIdx = selectedNounIdx,
                    showStress = progress.showStressMarks,
                    nativeLanguageMode = progress.nativeLanguageMode,
                    playingText = playingText,
                    onSelectNoun = { selectedNounIdx = it },
                    onSpeak = vm::speak
                )
                1 -> VerbsTab(
                    selectedIdx = selectedVerbIdx,
                    showStress = progress.showStressMarks,
                    playingText = playingText,
                    onSelectVerb = { selectedVerbIdx = it },
                    onSpeak = vm::speak
                )
                else -> CaseAspectDrillTab(
                    showStress = progress.showStressMarks,
                    onSpeak = vm::speak
                )
            }
        }
    }
}

private fun bulgarianCaseBridge(caseName: String): String = when {
    caseName.startsWith("Nominative") -> "БГ: основна форма (подлог — кой/какво)"
    caseName.startsWith("Genitive") -> "БГ: «на / от / без» + име (RU падеж без «на»)"
    caseName.startsWith("Dative") -> "БГ: «на / към» + име или «ми, ти, му…»"
    caseName.startsWith("Accusative") -> "БГ: пряко допълнение / «в, на» (посока)"
    caseName.startsWith("Instrumental") -> "БГ: «с / със» + име (инструмент/компания)"
    caseName.startsWith("Prepositional") -> "БГ: «в / на / за / при» (място/тема)"
    else -> ""
}

@Composable
private fun CasesTab(
    selectedIdx: Int,
    showStress: Boolean,
    nativeLanguageMode: NativeLanguageMode,
    playingText: String?,
    onSelectNoun: (Int) -> Unit,
    onSpeak: (String) -> Unit
) {
    val noun = NounDeclensions[selectedIdx.coerceIn(0, NounDeclensions.lastIndex)]
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "noun_picker") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NounDeclensions.size) { idx ->
                    val item = NounDeclensions[idx]
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { onSelectNoun(idx) },
                        label = { Text(if (showStress) item.lemma else RussianText.stripStress(item.lemma)) },
                        shape = TileShape
                    )
                }
            }
        }

        item(key = "noun_header") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showStress) noun.lemma else RussianText.stripStress(noun.lemma),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${noun.en} · БГ: ${noun.bg} · ${noun.tag}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (nativeLanguageMode != NativeLanguageMode.ENGLISH &&
                            RussianText.stripStress(noun.lemma).equals("стол", ignoreCase = true)
                        ) {
                            Text(
                                text = "⚠ RU «стол» = маса · БГ «стол» = RU «стул»",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = RusColors.error,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = { onSpeak(noun.lemma) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear noun")
                    }
                }
            }
        }

        items(noun.rows, key = { "${noun.lemma}_${it.caseName}" }) { row ->
            val sing = if (showStress) row.singular else RussianText.stripStress(row.singular)
            val plur = if (showStress) row.plural else RussianText.stripStress(row.plural)
            val isPlaying = playingText == row.singular || playingText == row.plural
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isPlaying) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = row.caseName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = row.question,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (nativeLanguageMode != NativeLanguageMode.ENGLISH) {
                        val bridge = bulgarianCaseBridge(row.caseName)
                        if (bridge.isNotBlank()) {
                            BgContrastBanner(
                                text = bridge,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onSpeak(row.singular) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Singular", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(sing, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        Surface(
                            onClick = { if (row.plural != "—") onSpeak(row.plural) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = TileShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Plural", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(plur, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerbsTab(
    selectedIdx: Int,
    showStress: Boolean,
    playingText: String?,
    onSelectVerb: (Int) -> Unit,
    onSpeak: (String) -> Unit
) {
    val verb = VerbPairTables[selectedIdx.coerceIn(0, VerbPairTables.lastIndex)]
    fun fmt(s: String) = if (showStress) s else RussianText.stripStress(s)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "verb_picker") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VerbPairTables.size) { idx ->
                    val item = VerbPairTables[idx]
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { onSelectVerb(idx) },
                        label = { Text("${fmt(item.impf)} / ${fmt(item.pf)}") },
                        shape = TileShape
                    )
                }
            }
        }

        item(key = "verb_header") {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelBadge(text = verb.level)
                        Text("${verb.en} · БГ: ${verb.bg}", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${fmt(verb.impf)} (impf)  ↔  ${fmt(verb.pf)} (pf)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        item(key = "verb_conj_table") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Pronoun", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.7f))
                        Text("Present (impf)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Text("Future (pf)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    verb.presentForms.zip(verb.futurePfForms).forEach { (pres, fut) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fmt(pres.first), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.7f))
                            Text(
                                text = fmt(pres.second),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (playingText == "${pres.first} ${pres.second}") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSpeak("${pres.first} ${pres.second}") }
                            )
                            Text(
                                text = fmt(fut.second),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (playingText == "${fut.first} ${fut.second}") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSpeak("${fut.first} ${fut.second}") }
                            )
                        }
                    }
                }
            }
        }

        item(key = "verb_past_imp") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Past (impf): ${fmt(verb.pastImpf)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Past (pf): ${fmt(verb.pastPf)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Imperative: ${fmt(verb.imperative)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun CaseAspectDrillTab(
    showStress: Boolean,
    onSpeak: (String) -> Unit
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var picked by remember(index) { mutableStateOf<String?>(null) }

    if (index >= LabDrillItems.size) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Lab drill complete!", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("$score / ${LabDrillItems.size} correct", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    index = 0
                    score = 0
                    picked = null
                },
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Practice again")
            }
        }
        return
    }

    val item = LabDrillItems[index]
    fun fmt(s: String) = if (showStress) s else RussianText.stripStress(s)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "drill_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LevelBadge(text = item.level)
                    Text("Item ${index + 1} / ${LabDrillItems.size}", style = MaterialTheme.typography.titleSmall)
                }
                Text("Score: $score", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        item(key = "drill_prompt") {
            Card(
                shape = TileShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = fmt(item.sentence),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (picked != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = fmt(item.explanation),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = { onSpeak(item.completedSentence) }, shape = TileShape) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hear full sentence")
                        }
                    }
                }
            }
        }

        items(item.options, key = { "opt_${index}_$it" }) { opt ->
            val isCorrect = opt == item.correct
            val isPicked = opt == picked
            val (bg, fg) = when {
                picked == null -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
                isCorrect -> RusColors.success to RusColors.onSuccess
                isPicked -> RusColors.error to RusColors.onError
                else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                onClick = {
                    if (picked == null) {
                        picked = opt
                        if (isCorrect) score++
                        onSpeak(item.completedSentence)
                    }
                },
                color = bg,
                contentColor = fg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = TileShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(opt), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (picked != null && isCorrect) Icon(Icons.Filled.Check, contentDescription = "Correct")
                    else if (picked != null && isPicked && !isCorrect) Icon(Icons.Filled.Close, contentDescription = "Wrong")
                }
            }
        }

        if (picked != null) {
            item(key = "drill_next") {
                Button(
                    onClick = { index++ },
                    shape = TileShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (index + 1 >= LabDrillItems.size) "Finish drill" else "Next")
                }
            }
        }
    }
}

package com.ian.bodytrack.jiujitsu

/** 寢技三大類。kana 給日文 TTS 念（避免漢字讀錯）。 */
enum class NewazaCategory(val zh: String, val ja: String, val kana: String, val romaji: String, val en: String) {
    OSAEKOMI("壓制技", "抑え込み技", "おさえこみわざ", "Osaekomi-waza", "Pins / Hold-downs"),
    SHIME("絞技", "絞め技", "しめわざ", "Shime-waza", "Chokes / Strangles"),
    KANSETSU("關節技", "関節技", "かんせつわざ", "Kansetsu-waza", "Joint locks"),
}

/**
 * 一個寢技動作。
 * @param ja 日文寫法（漢字或片假名）
 * @param kana 日文讀音（平假名／片假名），發音用
 * @param romaji 羅馬拼音；片假名外來語（BJJ 用語）則留空
 * @param en 英文（BJJ 常用名稱）
 * @param note 一句話說明
 */
data class Technique(
    val category: NewazaCategory,
    val zh: String,
    val ja: String,
    val kana: String,
    val romaji: String,
    val en: String,
    val note: String,
) {
    /** YouTube 英文搜尋：有羅馬拼音（柔道名稱）就一起搜，比較準。 */
    val youtubeEn: String
        get() = ytSearch(if (romaji.isNotBlank()) "$romaji $en tutorial" else "$en BJJ tutorial")

    /** YouTube 日文搜尋：去掉括號註記，加「やり方」。 */
    val youtubeJa: String
        get() = ytSearch("${ja.substringBefore('（')} やり方")
}

private fun ytSearch(q: String) =
    "https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(q, "UTF-8")

object Newaza {
    private val O = NewazaCategory.OSAEKOMI
    private val S = NewazaCategory.SHIME
    private val K = NewazaCategory.KANSETSU

    val all: List<Technique> = listOf(
        // ---------------- 壓制技 ----------------
        Technique(O, "袈裟固", "袈裟固め", "けさがため", "Kesa-gatame", "Scarf hold",
            "坐在對手側邊，一手抱頸、一手夾住對手手臂，重心壓在胸口。"),
        Technique(O, "崩袈裟固", "崩れ袈裟固め", "くずれけさがため", "Kuzure-kesa-gatame", "Modified scarf hold",
            "袈裟固的變化：抱頸的手改從腋下穿過，比較不怕被翻。"),
        Technique(O, "後袈裟固", "後ろ袈裟固め", "うしろけさがため", "Ushiro-kesa-gatame", "Reverse scarf hold",
            "面朝對手腳的方向坐在側邊，用背與手臂控制上半身。"),
        Technique(O, "肩固", "肩固め", "かたがため", "Kata-gatame", "Shoulder hold",
            "把對手一手臂連同頭一起抱住；收緊就變成手臂三角絞。"),
        Technique(O, "上四方固", "上四方固め", "かみしほうがため", "Kami-shiho-gatame", "North-south hold",
            "從對手頭的方向壓上，兩手抓腰帶，胸口壓住對手胸口。"),
        Technique(O, "崩上四方固", "崩れ上四方固め", "くずれかみしほうがため", "Kuzure-kami-shiho-gatame", "Modified north-south hold",
            "上四方固的變化：一手從對手腋下穿過控制肩膀。"),
        Technique(O, "橫四方固（側壓）", "横四方固め", "よこしほうがため", "Yoko-shiho-gatame", "Side control",
            "從側面壓住，胸對胸，一手控頭、一手控腰或腿。"),
        Technique(O, "縱四方固（騎乘）", "縦四方固め", "たてしほうがため", "Tate-shiho-gatame", "Mount",
            "跨坐在對手身上，膝蓋夾緊，重心前壓。"),
        Technique(O, "膝壓腹", "ニーオンベリー", "ニーオンベリー", "", "Knee on belly",
            "一膝壓在對手腹部、另一腳撐開，機動性高的上位。"),
        Technique(O, "背後控制", "バックコントロール", "バックコントロール", "", "Back control",
            "在對手背後，雙腳鉤住大腿內側（掛鉤），雙手交叉控制上身。"),

        // ---------------- 絞技 ----------------
        Technique(S, "裸絞", "裸絞め", "はだかじめ", "Hadaka-jime", "Rear naked choke",
            "從背後用手臂勒住頸部兩側，不需抓衣服。"),
        Technique(S, "正十字絞", "並十字絞め", "なみじゅうじじめ", "Nami-juji-jime", "Cross collar choke",
            "雙手交叉抓對手衣領（拇指在內），手肘往外拉開收緊。"),
        Technique(S, "逆十字絞", "逆十字絞め", "ぎゃくじゅうじじめ", "Gyaku-juji-jime", "Reverse cross choke",
            "雙手交叉抓衣領（四指在內），用前臂壓頸部兩側。"),
        Technique(S, "片十字絞", "片十字絞め", "かたじゅうじじめ", "Kata-juji-jime", "Half cross choke",
            "一手拇指在內、一手四指在內抓衣領的十字絞。"),
        Technique(S, "送襟絞（弓箭絞）", "送り襟絞め", "おくりえりじめ", "Okuri-eri-jime", "Sliding collar choke / Bow and arrow choke",
            "從背後一手拉對手衣領、另一手拉下襬或腿，像拉弓一樣收緊。"),
        Technique(S, "片羽絞", "片羽絞め", "かたはじめ", "Kata-ha-jime", "Single wing choke",
            "從背後抓衣領，另一手把對手手臂往上抬並推頭。"),
        Technique(S, "三角絞", "三角絞め", "さんかくじめ", "Sankaku-jime", "Triangle choke",
            "用雙腿把對手的頭與一隻手臂鎖成三角形夾緊。"),
        Technique(S, "袖車絞", "袖車絞め", "そでぐるまじめ", "Sode-guruma-jime", "Ezekiel choke",
            "一手穿過頸後抓自己袖口，另一手前臂切過喉部收緊。"),
        Technique(S, "手臂三角絞", "肩固め（アームトライアングル）", "かたがため", "Kata-gatame", "Arm-triangle choke",
            "把對手手臂連頭一起抱住，用自己的肩與手臂壓頸動脈。"),
        Technique(S, "斷頭台絞", "ギロチンチョーク", "ギロチンチョーク", "", "Guillotine choke",
            "正面用手臂環住對手頸部往上拉，常配合封閉式防禦。"),
        Technique(S, "達斯絞", "ダースチョーク", "ダースチョーク", "", "D'Arce choke",
            "手臂從對手腋下穿過頸部，與另一手扣成手臂三角。"),
        Technique(S, "森蚺絞", "アナコンダチョーク", "アナコンダチョーク", "", "Anaconda choke",
            "從正面穿過頸部與腋下，扣手後滾向側邊收緊。"),
        Technique(S, "環絞", "ループチョーク", "ループチョーク", "", "Loop choke",
            "一手抓深領口，頭從下方鑽過，以衣領繞頸收緊。"),
        Technique(S, "球棒絞", "ベースボールチョーク", "ベースボールチョーク", "", "Baseball bat choke",
            "雙手像握球棒一樣上下抓衣領，轉身收緊。"),

        // ---------------- 關節技 ----------------
        Technique(K, "十字固（腕十字）", "腕挫ぎ十字固め", "うでひしぎじゅうじがため", "Ude-hishigi-juji-gatame", "Armbar",
            "雙腳壓住對手胸與頭，夾住手臂、拇指朝上，挺髖反折手肘。"),
        Technique(K, "腕固", "腕挫ぎ腕固め", "うでひしぎうでがため", "Ude-hishigi-ude-gatame", "Straight arm lock",
            "把對手伸直的手臂夾在頸側，雙手壓手肘反折。"),
        Technique(K, "膝固", "腕挫ぎ膝固め", "うでひしぎひざがため", "Ude-hishigi-hiza-gatame", "Knee arm lock",
            "用膝蓋抵住對手手肘外側，雙手拉手腕反折。"),
        Technique(K, "腋固", "腕挫ぎ腋固め", "うでひしぎわきがため", "Ude-hishigi-waki-gatame", "Armpit lock",
            "用腋下夾住對手伸直的手臂，身體下壓反折手肘。"),
        Technique(K, "腹固", "腕挫ぎ腹固め", "うでひしぎはらがため", "Ude-hishigi-hara-gatame", "Stomach arm lock",
            "用腹部壓住對手伸直的手肘反折。"),
        Technique(K, "三角固", "腕挫ぎ三角固め", "うでひしぎさんかくがため", "Ude-hishigi-sankaku-gatame", "Triangle armbar",
            "三角絞的姿勢中，改拉直對手手臂反折手肘。"),
        Technique(K, "腕緘（美式鎖）", "腕緘み", "うでがらみ", "Ude-garami", "Americana",
            "對手手肘彎曲、手掌朝上，壓手腕往地面、抬手肘，扭轉肩關節。"),
        Technique(K, "木村鎖", "キムラ（逆腕緘み）", "キムラ", "Gyaku-ude-garami", "Kimura",
            "腕緘的反方向：手掌朝下往背後扭，以木村政彥命名。"),
        Technique(K, "肩胛鎖", "オモプラッタ", "オモプラッタ", "", "Omoplata",
            "用雙腿纏住對手手臂並轉身，以腿當槓桿扭轉肩關節。"),
        Technique(K, "手腕鎖", "手首固め", "てくびがため", "Tekubi-gatame", "Wrist lock",
            "把對手手腕往內或往外折，速度快、容易受傷要小心。"),
        Technique(K, "直踝鎖（阿基里斯腱固）", "アキレス腱固め", "あきれすけんがため", "Akiresu-ken-gatame", "Straight ankle lock",
            "用腋下夾住對手腳踝，前臂抵住阿基里斯腱，挺胸反折。"),
        Technique(K, "膝十字固（膝鎖）", "膝十字固め", "ひざじゅうじがため", "Hiza-juji-gatame", "Kneebar",
            "像腕十字一樣夾住對手的腿，挺髖反折膝蓋。"),
        Technique(K, "腳跟鉤", "ヒールフック", "ヒールフック", "", "Heel hook",
            "控制對手的腿後扭轉腳跟，傷害膝蓋韌帶，危險性高。"),
        Technique(K, "腳趾鎖", "トーホールド", "トーホールド", "", "Toe hold",
            "抓住對手腳掌往內扭，類似腳的木村鎖。"),
        Technique(K, "足緘", "足緘み", "あしがらみ", "Ashi-garami", "Leg entanglement",
            "用雙腿纏住對手一條腿的控制位置，是多數腿鎖的起點。"),
    )

    fun of(c: NewazaCategory) = all.filter { it.category == c }
}

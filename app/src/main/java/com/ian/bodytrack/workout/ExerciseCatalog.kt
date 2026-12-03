package com.ian.bodytrack.workout

import com.ian.bodytrack.data.CustomExercise
import com.ian.bodytrack.workout.Equip.Barbell
import com.ian.bodytrack.workout.Equip.Dumbbell
import com.ian.bodytrack.workout.Equip.Handle

enum class Muscle(val zh: String, val en: String) {
    PEC("胸大肌", "Pectoralis major"),
    PEC_UPPER("胸大肌上束", "Pectoralis major (clavicular)"),
    DELT_ANT("三角肌前束", "Anterior deltoid"),
    DELT_LAT("三角肌中束", "Lateral deltoid"),
    DELT_POST("三角肌後束", "Posterior deltoid"),
    TRICEPS("肱三頭肌", "Triceps brachii"),
    BICEPS("肱二頭肌", "Biceps brachii"),
    BRACHIALIS("肱肌", "Brachialis"),
    BRACHIORADIALIS("肱橈肌", "Brachioradialis"),
    WRIST_FLEX("腕屈肌群", "Wrist flexors"),
    WRIST_EXT("腕伸肌群", "Wrist extensors"),
    LATS("背闊肌", "Latissimus dorsi"),
    TERES_MAJOR("大圓肌", "Teres major"),
    TRAP_UPPER("斜方肌上束", "Upper trapezius"),
    TRAP_MID("斜方肌中下束", "Middle/lower trapezius"),
    RHOMBOIDS("菱形肌", "Rhomboids"),
    ROTATOR("旋轉肌袖（棘下肌、小圓肌）", "Rotator cuff (infraspinatus, teres minor)"),
    SERRATUS("前鋸肌", "Serratus anterior"),
    ERECTOR("豎脊肌", "Erector spinae"),
    RECTUS_ABS("腹直肌", "Rectus abdominis"),
    OBLIQUES("腹斜肌", "Obliques"),
    TVA("腹橫肌", "Transversus abdominis"),
    ILIOPSOAS("髂腰肌", "Iliopsoas"),
    GLUTE_MAX("臀大肌", "Gluteus maximus"),
    GLUTE_MED("臀中肌", "Gluteus medius"),
    QUADS("股四頭肌", "Quadriceps"),
    RECTUS_FEM("股直肌", "Rectus femoris"),
    HAMS("腿後肌群", "Hamstrings"),
    ADDUCTORS("內收肌群", "Adductors"),
    GASTROC("腓腸肌", "Gastrocnemius"),
    SOLEUS("比目魚肌", "Soleus"),
    TIB_ANT("脛前肌", "Tibialis anterior");

    val label: String get() = "$zh $en"

    companion object {
        /** 從「胸大肌 Pectoralis major」這類字串找出肌肉（自訂動作的文字也適用）；多個符合時取名稱最長者。 */
        fun parse(s: String): Muscle? = entries
            .filter { s.contains(it.zh) || s.contains(it.en, ignoreCase = true) }
            .maxByOrNull { maxOf(if (s.contains(it.zh)) it.zh.length else 0, if (s.contains(it.en, true)) it.en.length else 0) }
    }
}

enum class MuscleGroup(val zh: String, val en: String) {
    CHEST("胸", "Chest"), BACK("背", "Back"), SHOULDERS("肩", "Shoulders"),
    ARMS("手臂", "Arms"), LEGS("腿臀", "Legs & Glutes"), CORE("核心", "Core"), OTHER("其他", "Other");
}

enum class EquipType(val zh: String, val en: String) {
    BARBELL("槓鈴", "Barbell"), DUMBBELL("啞鈴", "Dumbbell"), MACHINE("器械", "Machine"),
    CABLE("繩索", "Cable"), BODYWEIGHT("自體重", "Bodyweight"), OTHER("其他", "Other");
}

/** App 內使用的統一動作資料（內建或自訂）。 */
data class Exercise(
    val id: String,
    val zh: String,
    val en: String,
    val group: MuscleGroup,
    val equip: EquipType,
    val primary: List<String>,
    val synergists: List<String>,
    val antagonists: List<String>,
    val cues: List<String>,
    val figure: Figure?,
    val custom: Boolean = false,
)

private fun m(vararg x: Muscle) = x.map { it.label }

private fun ex(
    id: String, zh: String, en: String, group: MuscleGroup, equip: EquipType,
    primary: List<String>, syn: List<String>, ant: List<String>, cues: List<String>, fig: Figure,
) = Exercise(id, zh, en, group, equip, primary, syn, ant, cues, fig)

// 常用的固定姿勢片段
private const val UP = 90f
private const val DOWN = -90f
private fun standing(torso: Float = 90f, ua: Float = DOWN, fa: Float = DOWN, hipY: Float = 46f, hipX: Float = 50f) =
    Pose(hipX, hipY, torso, ua, fa, -92f, -90f)

object ExerciseCatalog {
    private val pushAnt = m(Muscle.DELT_POST, Muscle.RHOMBOIDS, Muscle.TRAP_MID, Muscle.BICEPS)
    private val pullVertAnt = m(Muscle.DELT_ANT, Muscle.DELT_LAT, Muscle.PEC_UPPER, Muscle.TRICEPS)
    private val pullHorizAnt = m(Muscle.PEC, Muscle.DELT_ANT, Muscle.TRICEPS)
    private val kneeExtAnt = m(Muscle.HAMS, Muscle.ILIOPSOAS)
    private val hipExtAnt = m(Muscle.ILIOPSOAS, Muscle.RECTUS_FEM, Muscle.RECTUS_ABS)

    // 共用的器材組
    private val flatBench = listOf(Equip.Floor(4f), Equip.Line(15f, 30f, 72f, 30f, 3f), Equip.Line(22f, 30f, 22f, 4f, 2f), Equip.Line(65f, 30f, 65f, 4f, 2f))
    private val seatFront = listOf(Equip.Floor(2f), Equip.Box(38f, 41f, 24f, 4f))
    private val seatSide = listOf(Equip.Floor(7f), Equip.Box(28f, 23f, 24f, 4f), Equip.Line(35f, 27f, 32f, 62f, 3f))

    val builtIn: List<Exercise> = listOf(
        // ---------------- 胸 ----------------
        ex("bench_press", "槓鈴臥推", "Barbell Bench Press", MuscleGroup.CHEST, EquipType.BARBELL,
            m(Muscle.PEC), m(Muscle.DELT_ANT, Muscle.TRICEPS, Muscle.SERRATUS), pushAnt,
            listOf("肩胛骨後收下壓、上背貼緊椅面", "槓鈴下放到乳頭下緣，手肘約 45–60°", "腳踩穩地面，推起時不要聳肩"),
            Figure(false, Pose(55f, 34f, 180f, UP, UP, -30f, -100f), Pose(55f, 34f, 180f, -70f, UP, -30f, -100f), flatBench + Barbell)),
        ex("incline_db_press", "上斜啞鈴臥推", "Incline Dumbbell Press", MuscleGroup.CHEST, EquipType.DUMBBELL,
            m(Muscle.PEC_UPPER), m(Muscle.DELT_ANT, Muscle.TRICEPS), pushAnt,
            listOf("椅背 30–45°", "啞鈴下放到上胸兩側，感覺上胸伸展", "推起時兩顆啞鈴往中間靠，不要互撞"),
            Figure(false, Pose(60f, 32f, 145f, 75f, 75f, -10f, -100f), Pose(60f, 32f, 145f, -60f, 80f, -10f, -100f),
                listOf(Equip.Floor(6f), Equip.Line(63f, 28f, 36f, 47f, 3f), Equip.Line(55f, 28f, 55f, 6f, 2f), Dumbbell))),
        ex("machine_chest_press", "坐姿推胸機", "Machine Chest Press", MuscleGroup.CHEST, EquipType.MACHINE,
            m(Muscle.PEC), m(Muscle.DELT_ANT, Muscle.TRICEPS), pushAnt,
            listOf("把手對齊胸中段", "背貼靠墊，推出時不要鎖死手肘", "回程慢慢控制，感覺胸部伸展"),
            Figure(false, Pose(40f, 28f, 95f, 0f, 0f, 0f, -95f), Pose(40f, 28f, 95f, -160f, 10f, 0f, -95f),
                seatSide + Equip.Lever(72f, 88f) + Handle)),
        ex("pec_deck", "蝴蝶機夾胸", "Pec Deck / Machine Fly", MuscleGroup.CHEST, EquipType.MACHINE,
            m(Muscle.PEC), m(Muscle.DELT_ANT), m(Muscle.DELT_POST, Muscle.RHOMBOIDS, Muscle.TRAP_MID),
            listOf("手肘微彎並固定角度", "想像用上臂內側把兩邊抱在一起", "張開時到胸部有伸展感即可，不要過度"),
            Figure(true, Pose(50f, 45f, 90f, 0f, UP, -60f, -90f), Pose(50f, 45f, 90f, 145f, 95f, -60f, -90f),
                listOf(Equip.Floor(6f), Equip.Box(38f, 41f, 24f, 4f), Handle))),
        ex("cable_crossover", "繩索夾胸", "Cable Crossover", MuscleGroup.CHEST, EquipType.CABLE,
            m(Muscle.PEC), m(Muscle.DELT_ANT, Muscle.SERRATUS), m(Muscle.DELT_POST, Muscle.RHOMBOIDS, Muscle.TRAP_MID),
            listOf("身體微前傾、一腳在前站穩", "由上往下、往內畫弧線", "兩手在身體前下方交會後停一下"),
            Figure(true, standing(ua = 30f, fa = 20f), standing(ua = -120f, fa = -120f),
                listOf(Equip.Floor(5f), Equip.Cable(97f, 100f), Handle))),
        ex("dips", "雙槓撐體", "Chest Dips", MuscleGroup.CHEST, EquipType.BODYWEIGHT,
            m(Muscle.PEC, Muscle.TRICEPS), m(Muscle.DELT_ANT), m(Muscle.LATS, Muscle.BICEPS),
            listOf("身體前傾約 20–30° 偏重胸部，直立偏重三頭", "下降到上臂約與地面平行", "肩膀有不適就減少深度"),
            Figure(false, Pose(50f, 40f, 100f, -80f, -90f, -80f, -150f), Pose(52f, 24f, 105f, -135f, -10f, -80f, -150f),
                listOf(Equip.Line(40f, 40f, 58f, 40f, 3f), Equip.Line(56f, 40f, 56f, 0f, 2f)))),
        ex("push_up", "伏地挺身", "Push-up", MuscleGroup.CHEST, EquipType.BODYWEIGHT,
            m(Muscle.PEC), m(Muscle.DELT_ANT, Muscle.TRICEPS, Muscle.SERRATUS, Muscle.RECTUS_ABS), pushAnt,
            listOf("身體從頭到腳一直線，核心收緊", "手掌略寬於肩", "胸口接近地面再推起"),
            Figure(false, Pose(55f, 28f, 160f, DOWN, DOWN, -22f, -22f), Pose(55f, 18f, 170f, -30f, -150f, -12f, -12f),
                listOf(Equip.Floor(9f)))),

        // ---------------- 背 ----------------
        ex("lat_pulldown", "滑輪下拉", "Lat Pulldown", MuscleGroup.BACK, EquipType.CABLE,
            m(Muscle.LATS), m(Muscle.TERES_MAJOR, Muscle.BICEPS, Muscle.BRACHIALIS, Muscle.TRAP_MID, Muscle.RHOMBOIDS), pullVertAnt,
            listOf("先把肩胛骨往下壓再拉", "把手肘往下、往口袋方向帶", "拉到上胸，身體不要大幅後仰"),
            Figure(true, Pose(50f, 40f, 90f, 70f, 80f, -60f, -90f), Pose(50f, 40f, 90f, -30f, UP, -60f, -90f),
                seatFront + Equip.CenterCable(50f, 108f) + Equip.BarAcross)),
        ex("pull_up", "引體向上", "Pull-up", MuscleGroup.BACK, EquipType.BODYWEIGHT,
            m(Muscle.LATS), m(Muscle.TERES_MAJOR, Muscle.BICEPS, Muscle.BRACHIALIS, Muscle.TRAP_MID, Muscle.RHOMBOIDS, Muscle.RECTUS_ABS), pullVertAnt,
            listOf("從完全懸吊開始，先下壓肩胛", "胸口往槓靠近，下巴過槓", "下降要控制，不要甩動"),
            Figure(true, Pose(50f, 40f, 90f, 70f, 80f, -95f, -100f), Pose(50f, 58f, 90f, -10f, 120f, -95f, -100f),
                listOf(Equip.Line(15f, 98f, 85f, 98f, 3f)))),
        ex("seated_cable_row", "坐姿繩索划船", "Seated Cable Row", MuscleGroup.BACK, EquipType.CABLE,
            m(Muscle.LATS, Muscle.RHOMBOIDS, Muscle.TRAP_MID), m(Muscle.DELT_POST, Muscle.BICEPS, Muscle.ERECTOR), pullHorizAnt,
            listOf("挺胸、腰背保持中立", "手肘貼近身體往後拉到腹部", "前伸時讓肩胛骨向前，感覺背部伸展"),
            Figure(false, Pose(35f, 25f, 100f, -5f, -5f, 10f, -20f), Pose(35f, 25f, 95f, -165f, 10f, 10f, -20f),
                listOf(Equip.Floor(15f), Equip.Box(20f, 19f, 25f, 5f), Equip.Line(80f, 14f, 80f, 34f, 3f), Equip.Cable(84f, 27f), Handle))),
        ex("one_arm_db_row", "單臂啞鈴划船", "One-arm Dumbbell Row", MuscleGroup.BACK, EquipType.DUMBBELL,
            m(Muscle.LATS), m(Muscle.TERES_MAJOR, Muscle.RHOMBOIDS, Muscle.TRAP_MID, Muscle.DELT_POST, Muscle.BICEPS), pullHorizAnt,
            listOf("單手單膝撐在椅上，背部平直", "把手肘往髖部方向拉", "頂端停一下，下放到手臂完全伸直"),
            Figure(false, Pose(60f, 45f, 170f, DOWN, DOWN, -95f, -90f), Pose(60f, 45f, 170f, 30f, DOWN, -95f, -90f),
                listOf(Equip.Floor(4f), Equip.Line(10f, 30f, 45f, 30f, 3f), Equip.Line(15f, 30f, 15f, 4f, 2f), Dumbbell))),
        ex("barbell_row", "槓鈴划船", "Barbell Bent-over Row", MuscleGroup.BACK, EquipType.BARBELL,
            m(Muscle.LATS, Muscle.RHOMBOIDS, Muscle.TRAP_MID), m(Muscle.DELT_POST, Muscle.BICEPS, Muscle.ERECTOR, Muscle.HAMS), pullHorizAnt,
            listOf("髖關節前傾約 45°，膝蓋微彎", "槓鈴沿大腿拉到下腹", "全程背部中立，不要用身體甩"),
            Figure(false, Pose(60f, 45f, 145f, DOWN, DOWN, -80f, -100f), Pose(60f, 45f, 145f, -20f, -100f, -80f, -100f),
                listOf(Equip.Floor(4f), Barbell))),
        ex("machine_row", "坐姿划船機", "Chest-supported Machine Row", MuscleGroup.BACK, EquipType.MACHINE,
            m(Muscle.LATS, Muscle.RHOMBOIDS, Muscle.TRAP_MID), m(Muscle.DELT_POST, Muscle.BICEPS), pullHorizAnt,
            listOf("胸口貼緊胸墊", "手肘往後拉，肩胛骨夾緊", "回程讓肩胛骨完全前伸"),
            Figure(false, Pose(40f, 28f, 90f, 0f, 0f, 0f, -95f), Pose(40f, 28f, 90f, 180f, 0f, 0f, -95f),
                listOf(Equip.Floor(7f), Equip.Box(28f, 23f, 24f, 4f), Equip.Box(44f, 42f, 4f, 16f), Equip.Lever(74f, 90f), Handle))),
        ex("straight_arm_pulldown", "直臂下壓", "Straight-arm Pulldown", MuscleGroup.BACK, EquipType.CABLE,
            m(Muscle.LATS), m(Muscle.TERES_MAJOR, Muscle.TRICEPS, Muscle.RECTUS_ABS), m(Muscle.DELT_ANT, Muscle.PEC_UPPER),
            listOf("手臂伸直、手肘微彎固定", "用背闊肌把手往大腿方向壓", "不要用三頭或身體下壓"),
            Figure(false, standing(torso = 100f, hipX = 55f, ua = 50f, fa = 50f), standing(torso = 100f, hipX = 55f, ua = -80f, fa = -80f),
                listOf(Equip.Floor(5f), Equip.Cable(92f, 100f), Handle))),
        ex("deadlift", "硬舉", "Deadlift", MuscleGroup.BACK, EquipType.BARBELL,
            m(Muscle.GLUTE_MAX, Muscle.HAMS, Muscle.ERECTOR), m(Muscle.QUADS, Muscle.ADDUCTORS, Muscle.TRAP_UPPER, Muscle.LATS, Muscle.WRIST_FLEX), hipExtAnt,
            listOf("槓鈴貼近小腿，背部打直", "用腳推地、髖膝一起伸直", "下放時髖先往後，槓沿腿下降"),
            Figure(false, Pose(52f, 32f, 140f, DOWN, DOWN, -150f, -75f), Pose(52f, 46f, 92f, DOWN, DOWN, -95f, -92f),
                listOf(Equip.Floor(3f), Barbell))),

        // ---------------- 肩 ----------------
        ex("ohp", "站姿槓鈴肩推", "Overhead Press", MuscleGroup.SHOULDERS, EquipType.BARBELL,
            m(Muscle.DELT_ANT), m(Muscle.DELT_LAT, Muscle.TRICEPS, Muscle.TRAP_UPPER, Muscle.SERRATUS), m(Muscle.LATS, Muscle.TERES_MAJOR, Muscle.BICEPS),
            listOf("臀部與腹部收緊，不要後仰", "槓鈴從鎖骨推到頭頂正上方", "推過頭時頭稍微往前穿過"),
            Figure(false, standing(hipY = 40f, ua = -70f, fa = 95f), standing(hipY = 40f, ua = 80f, fa = 85f),
                listOf(Equip.Floor(-1f), Barbell))),
        ex("db_shoulder_press", "坐姿啞鈴肩推", "Seated Dumbbell Shoulder Press", MuscleGroup.SHOULDERS, EquipType.DUMBBELL,
            m(Muscle.DELT_ANT, Muscle.DELT_LAT), m(Muscle.TRICEPS, Muscle.TRAP_UPPER), m(Muscle.LATS, Muscle.TERES_MAJOR),
            listOf("椅背約 80–90°", "啞鈴從耳朵高度推到頭頂", "手肘略在身體前方，保護肩關節"),
            Figure(true, Pose(50f, 40f, 90f, 0f, UP, -60f, -90f), Pose(50f, 40f, 90f, 70f, 95f, -60f, -90f), seatFront + Dumbbell)),
        ex("machine_shoulder_press", "肩推機", "Machine Shoulder Press", MuscleGroup.SHOULDERS, EquipType.MACHINE,
            m(Muscle.DELT_ANT, Muscle.DELT_LAT), m(Muscle.TRICEPS), m(Muscle.LATS, Muscle.TERES_MAJOR),
            listOf("座椅高度讓把手在肩膀高度", "推起不鎖死手肘", "下放時控制，不要彈"),
            Figure(true, Pose(50f, 40f, 90f, 0f, UP, -60f, -90f), Pose(50f, 40f, 90f, 70f, 95f, -60f, -90f), seatFront + Handle)),
        ex("lateral_raise", "啞鈴側平舉", "Dumbbell Lateral Raise", MuscleGroup.SHOULDERS, EquipType.DUMBBELL,
            m(Muscle.DELT_LAT), m(Muscle.DELT_ANT, Muscle.TRAP_UPPER, Muscle.SERRATUS), m(Muscle.LATS, Muscle.PEC, Muscle.TERES_MAJOR),
            listOf("手肘微彎，用手肘帶動往兩側舉", "舉到與肩同高，不要聳肩", "下放慢、控制 2–3 秒"),
            Figure(true, standing(ua = -80f, fa = -80f), standing(ua = 0f, fa = 0f), listOf(Equip.Floor(5f), Dumbbell))),
        ex("cable_lateral_raise", "繩索側平舉", "Cable Lateral Raise", MuscleGroup.SHOULDERS, EquipType.CABLE,
            m(Muscle.DELT_LAT), m(Muscle.DELT_ANT, Muscle.TRAP_UPPER), m(Muscle.LATS, Muscle.PEC),
            listOf("滑輪在最低點，從身體對側拉起", "全程張力比啞鈴均勻", "一次練一側較穩定"),
            Figure(true, standing(ua = -80f, fa = -80f), standing(ua = 0f, fa = 0f), listOf(Equip.Floor(5f), Equip.Cable(30f, 6f), Handle))),
        ex("reverse_fly", "反向飛鳥機（後三角）", "Reverse Pec Deck", MuscleGroup.SHOULDERS, EquipType.MACHINE,
            m(Muscle.DELT_POST), m(Muscle.RHOMBOIDS, Muscle.TRAP_MID, Muscle.ROTATOR), m(Muscle.PEC, Muscle.DELT_ANT),
            listOf("面向機器坐，胸口貼墊", "手臂微彎往兩側後方張開", "不要聳肩，感覺肩膀後側出力"),
            Figure(true, Pose(50f, 45f, 90f, 145f, 95f, -60f, -90f), Pose(50f, 45f, 90f, 0f, 0f, -60f, -90f),
                listOf(Equip.Floor(6f), Equip.Box(38f, 41f, 24f, 4f), Handle))),
        ex("face_pull", "臉拉", "Face Pull", MuscleGroup.SHOULDERS, EquipType.CABLE,
            m(Muscle.DELT_POST, Muscle.ROTATOR), m(Muscle.TRAP_MID, Muscle.RHOMBOIDS), m(Muscle.PEC, Muscle.DELT_ANT, Muscle.LATS),
            listOf("繩索在臉部高度", "拉向額頭並把手往外旋", "手肘高於手腕"),
            Figure(false, standing(hipX = 55f, ua = 0f, fa = 0f), standing(hipX = 55f, ua = 20f, fa = 160f),
                listOf(Equip.Floor(5f), Equip.Cable(96f, 82f), Handle))),
        ex("shrug", "啞鈴聳肩", "Dumbbell Shrug", MuscleGroup.SHOULDERS, EquipType.DUMBBELL,
            m(Muscle.TRAP_UPPER), m(Muscle.RHOMBOIDS, Muscle.WRIST_FLEX), m(Muscle.TRAP_MID, Muscle.LATS),
            listOf("肩膀直直往耳朵方向提", "頂端停 1 秒", "不要轉動肩膀"),
            Figure(true, standing(ua = DOWN, fa = DOWN), standing(ua = DOWN, fa = DOWN).copy(lift = 4f), listOf(Equip.Floor(5f), Dumbbell))),

        // ---------------- 手臂 ----------------
        ex("barbell_curl", "槓鈴彎舉", "Barbell Curl", MuscleGroup.ARMS, EquipType.BARBELL,
            m(Muscle.BICEPS), m(Muscle.BRACHIALIS, Muscle.BRACHIORADIALIS), m(Muscle.TRICEPS),
            listOf("上臂貼近身體不動", "彎舉到最高點收緊二頭", "下放到手臂接近伸直"),
            Figure(false, standing(), standing(ua = -85f, fa = 70f), listOf(Equip.Floor(5f), Barbell))),
        ex("incline_db_curl", "上斜啞鈴彎舉", "Incline Dumbbell Curl", MuscleGroup.ARMS, EquipType.DUMBBELL,
            m(Muscle.BICEPS), m(Muscle.BRACHIALIS, Muscle.BRACHIORADIALIS), m(Muscle.TRICEPS),
            listOf("椅背約 45–60°，手臂自然垂在身後", "彎舉時上臂保持不動", "底部充分伸展二頭長頭"),
            Figure(false, Pose(55f, 30f, 120f, -100f, -100f, -5f, -100f), Pose(55f, 30f, 120f, -100f, 40f, -5f, -100f),
                listOf(Equip.Floor(6f), Equip.Line(58f, 27f, 42f, 54f, 3f), Equip.Line(55f, 27f, 55f, 6f, 2f), Dumbbell))),
        ex("hammer_curl", "錘式彎舉", "Hammer Curl", MuscleGroup.ARMS, EquipType.DUMBBELL,
            m(Muscle.BRACHIORADIALIS, Muscle.BRACHIALIS), m(Muscle.BICEPS), m(Muscle.TRICEPS),
            listOf("掌心相對（中立握）", "上臂固定，彎舉到肩前", "練前臂份量與手臂厚度"),
            Figure(false, standing(), standing(ua = -85f, fa = 70f), listOf(Equip.Floor(5f), Dumbbell))),
        ex("preacher_curl", "牧師椅彎舉", "Preacher Curl", MuscleGroup.ARMS, EquipType.BARBELL,
            m(Muscle.BICEPS, Muscle.BRACHIALIS), m(Muscle.BRACHIORADIALIS), m(Muscle.TRICEPS),
            listOf("上臂整個貼在斜墊上", "底部不要完全鎖死手肘", "上去快、下來慢"),
            Figure(false, Pose(40f, 30f, 90f, -50f, -40f, 0f, -95f), Pose(40f, 30f, 90f, -50f, 75f, 0f, -95f),
                listOf(Equip.Floor(9f), Equip.Box(28f, 25f, 22f, 4f), Equip.Line(43f, 56f, 56f, 42f, 3.5f), Barbell))),
        ex("reverse_curl", "反握彎舉", "Reverse Curl", MuscleGroup.ARMS, EquipType.BARBELL,
            m(Muscle.BRACHIORADIALIS, Muscle.BRACHIALIS), m(Muscle.BICEPS, Muscle.WRIST_EXT), m(Muscle.TRICEPS),
            listOf("掌心朝下握槓", "上臂固定，手腕保持平直", "重量比正握輕約 30–40%"),
            Figure(false, standing(), standing(ua = -85f, fa = 70f), listOf(Equip.Floor(5f), Barbell))),
        ex("triceps_pushdown", "繩索三頭下壓", "Triceps Pushdown", MuscleGroup.ARMS, EquipType.CABLE,
            m(Muscle.TRICEPS), m(Muscle.WRIST_FLEX), m(Muscle.BICEPS, Muscle.BRACHIALIS),
            listOf("手肘夾在身體兩側不動", "往下壓到手臂伸直、繩子往外分開", "回到前臂約與地面平行"),
            Figure(false, standing(torso = 95f, ua = -95f, fa = 60f), standing(torso = 95f, ua = -95f, fa = -90f),
                listOf(Equip.Floor(5f), Equip.Cable(60f, 104f), Handle))),
        ex("overhead_triceps_ext", "過頭三頭伸展", "Overhead Triceps Extension", MuscleGroup.ARMS, EquipType.DUMBBELL,
            m(Muscle.TRICEPS), m(Muscle.SERRATUS), m(Muscle.BICEPS, Muscle.BRACHIALIS),
            listOf("上臂垂直、手肘朝前", "啞鈴下放到頭後，充分伸展三頭長頭", "推起時只動手肘"),
            Figure(false, standing(hipY = 40f, ua = 100f, fa = -120f), standing(hipY = 40f, ua = 100f, fa = 95f),
                listOf(Equip.Floor(-1f), Dumbbell))),
        ex("skull_crusher", "仰臥三頭伸展", "Lying Triceps Extension (Skull Crusher)", MuscleGroup.ARMS, EquipType.BARBELL,
            m(Muscle.TRICEPS), emptyList(), m(Muscle.BICEPS, Muscle.BRACHIALIS),
            listOf("上臂略往頭的方向傾斜", "槓鈴下放到額頭後方", "手肘不要往外開"),
            Figure(false, Pose(55f, 34f, 180f, 100f, UP, -30f, -100f), Pose(55f, 34f, 180f, 100f, 190f, -30f, -100f), flatBench + Barbell)),
        ex("wrist_curl", "腕彎舉", "Wrist Curl", MuscleGroup.ARMS, EquipType.DUMBBELL,
            m(Muscle.WRIST_FLEX), emptyList(), m(Muscle.WRIST_EXT),
            listOf("前臂放在大腿或椅上，手腕懸空", "只動手腕，掌心朝上捲起", "高次數 12–20 下"),
            Figure(false, Pose(40f, 30f, 100f, -60f, -5f, 0f, -95f, hand = -50f), Pose(40f, 30f, 100f, -60f, -5f, 0f, -95f, hand = 40f),
                listOf(Equip.Floor(9f), Equip.Box(28f, 25f, 22f, 4f), Dumbbell))),
        ex("farmers_walk", "農夫走路", "Farmer's Walk", MuscleGroup.ARMS, EquipType.DUMBBELL,
            m(Muscle.WRIST_FLEX, Muscle.TRAP_UPPER), m(Muscle.OBLIQUES, Muscle.TVA, Muscle.GLUTE_MED), m(Muscle.WRIST_EXT),
            listOf("抬頭挺胸、肩膀下壓", "步伐小而穩", "以時間或距離計：20–40 公尺一組"),
            Figure(false, Pose(50f, 46f, 90f, DOWN, DOWN, -70f, -95f, thigh2 = -110f, shin2 = -85f),
                Pose(50f, 46f, 90f, DOWN, DOWN, -110f, -85f, thigh2 = -70f, shin2 = -95f), listOf(Equip.Floor(5f), Dumbbell))),

        // ---------------- 腿臀 ----------------
        ex("squat", "槓鈴深蹲", "Barbell Back Squat", MuscleGroup.LEGS, EquipType.BARBELL,
            m(Muscle.QUADS, Muscle.GLUTE_MAX), m(Muscle.ADDUCTORS, Muscle.HAMS, Muscle.ERECTOR, Muscle.SOLEUS), kneeExtAnt,
            listOf("腳掌踩穩，膝蓋與腳尖同方向", "髖與膝一起彎，蹲到大腿約平行或更低", "全程背部中立、核心收緊"),
            Figure(false, Pose(50f, 46f, 90f, -110f, 60f, -92f, -88f), Pose(37f, 24f, 55f, -150f, 20f, -5f, -110f),
                listOf(Equip.Floor(2f), Equip.BarOnBack))),
        ex("leg_press", "腿推機", "Leg Press", MuscleGroup.LEGS, EquipType.MACHINE,
            m(Muscle.QUADS, Muscle.GLUTE_MAX), m(Muscle.ADDUCTORS, Muscle.HAMS), kneeExtAnt,
            listOf("下背與臀部貼緊椅墊", "下放到膝蓋約 90° 或下背開始離墊前", "推起不要鎖死膝蓋"),
            Figure(false, Pose(30f, 25f, 130f, -60f, 0f, 35f, 35f), Pose(30f, 25f, 130f, -60f, 0f, 80f, -16f),
                listOf(Equip.Line(34f, 21f, 12f, 47f, 3.5f), Equip.Box(22f, 14f, 18f, 6f), Equip.FootPlate(125f)))),
        ex("leg_extension", "腿伸屈機", "Leg Extension", MuscleGroup.LEGS, EquipType.MACHINE,
            m(Muscle.QUADS), emptyList(), m(Muscle.HAMS),
            listOf("膝蓋對齊機器轉軸", "伸直到頂端停 1 秒", "下放慢慢控制"),
            Figure(false, Pose(40f, 35f, 95f, -80f, -30f, 0f, DOWN), Pose(40f, 35f, 95f, -80f, -30f, 0f, -5f),
                listOf(Equip.Floor(4f), Equip.Box(28f, 30f, 34f, 5f), Equip.Line(34f, 35f, 32f, 66f, 3f), Equip.AnkleRoller(61f, 35f)))),
        ex("leg_curl", "坐姿腿彎舉", "Seated Leg Curl", MuscleGroup.LEGS, EquipType.MACHINE,
            m(Muscle.HAMS), m(Muscle.GASTROC), m(Muscle.QUADS),
            listOf("膝蓋對齊轉軸，大腿壓墊固定", "往下往後勾到最底", "回程控制，不要讓重量彈回"),
            Figure(false, Pose(40f, 35f, 100f, -80f, -30f, 0f, -10f), Pose(40f, 35f, 100f, -80f, -30f, 0f, -120f),
                listOf(Equip.Floor(4f), Equip.Box(28f, 30f, 34f, 5f), Equip.Line(34f, 35f, 30f, 66f, 3f), Equip.AnkleRoller(61f, 35f)))),
        ex("rdl", "羅馬尼亞硬舉", "Romanian Deadlift", MuscleGroup.LEGS, EquipType.BARBELL,
            m(Muscle.HAMS, Muscle.GLUTE_MAX), m(Muscle.ERECTOR, Muscle.ADDUCTORS, Muscle.WRIST_FLEX), hipExtAnt,
            listOf("膝蓋微彎固定，髖往後推", "槓沿大腿下降到腿後有強烈伸展感", "背部保持中立，不要圓背"),
            Figure(false, Pose(50f, 46f, 90f, DOWN, DOWN, -92f, -90f), Pose(55f, 44f, 155f, DOWN, DOWN, -100f, -88f),
                listOf(Equip.Floor(3f), Barbell))),
        ex("hip_thrust", "臀推", "Barbell Hip Thrust", MuscleGroup.LEGS, EquipType.BARBELL,
            m(Muscle.GLUTE_MAX), m(Muscle.HAMS, Muscle.ADDUCTORS, Muscle.QUADS), hipExtAnt,
            listOf("上背靠在椅邊，下巴微收", "腳跟推地把髖推高到身體成一直線", "頂端夾臀停 1–2 秒"),
            Figure(false, Pose(50f, 14f, 150f, -40f, -5f, 20f, -85f), Pose(50f, 28f, 175f, -40f, -5f, -15f, -85f),
                listOf(Equip.Floor(1f), Equip.Box(6f, 1f, 18f, 24f), Equip.BarOnHip))),
        ex("calf_raise", "站姿提踵", "Standing Calf Raise", MuscleGroup.LEGS, EquipType.MACHINE,
            m(Muscle.GASTROC, Muscle.SOLEUS), emptyList(), m(Muscle.TIB_ANT),
            listOf("前腳掌踩在踏階邊緣", "腳跟往下充分伸展再踮到最高", "頂端停 1–2 秒，不要彈"),
            Figure(false, standing(hipY = 46f), standing(hipY = 50f).copy(foot = -35f),
                listOf(Equip.Floor(2f), Equip.Box(48f, 2f, 16f, 4f)))),
        ex("lunge", "啞鈴弓步蹲", "Dumbbell Lunge", MuscleGroup.LEGS, EquipType.DUMBBELL,
            m(Muscle.QUADS, Muscle.GLUTE_MAX), m(Muscle.ADDUCTORS, Muscle.HAMS, Muscle.GLUTE_MED), kneeExtAnt,
            listOf("前腳踩穩，膝蓋與腳尖同方向", "後膝往地面下降", "用前腳推回"),
            Figure(false, Pose(50f, 46f, 90f, DOWN, DOWN, -80f, -95f, thigh2 = -100f, shin2 = -90f),
                Pose(48f, 30f, 92f, DOWN, DOWN, -10f, -95f, thigh2 = -110f, shin2 = -170f), listOf(Equip.Floor(5f), Dumbbell))),

        // ---------------- 核心 ----------------
        ex("plank", "棒式", "Plank", MuscleGroup.CORE, EquipType.BODYWEIGHT,
            m(Muscle.TVA, Muscle.RECTUS_ABS), m(Muscle.OBLIQUES, Muscle.GLUTE_MAX, Muscle.SERRATUS), m(Muscle.ERECTOR),
            listOf("手肘在肩膀正下方", "臀部夾緊、肚臍往內收", "以秒數記錄（重量欄填 0、次數填秒數）"),
            Figure(false, Pose(55f, 20f, 172f, -95f, 180f, -8f, -8f), Pose(55f, 21f, 172f, -95f, 180f, -8f, -8f),
                listOf(Equip.Floor(8f)))),
        ex("cable_crunch", "跪姿繩索捲腹", "Cable Crunch", MuscleGroup.CORE, EquipType.CABLE,
            m(Muscle.RECTUS_ABS), m(Muscle.OBLIQUES), m(Muscle.ERECTOR),
            listOf("跪姿，繩子放在頭兩側", "用腹肌把肋骨往骨盆捲", "髖部不要前後移動"),
            Figure(false, Pose(50f, 30f, 95f, 110f, -60f, DOWN, 180f), Pose(50f, 30f, 150f, 110f, -60f, DOWN, 180f),
                listOf(Equip.Floor(9f), Equip.Cable(40f, 104f), Handle))),
        ex("hanging_leg_raise", "懸垂舉腿", "Hanging Leg Raise", MuscleGroup.CORE, EquipType.BODYWEIGHT,
            m(Muscle.RECTUS_ABS, Muscle.ILIOPSOAS), m(Muscle.OBLIQUES, Muscle.RECTUS_FEM), m(Muscle.ERECTOR, Muscle.GLUTE_MAX),
            listOf("懸吊時肩膀下壓、不要甩", "骨盆往後捲，把腿抬起", "慢慢放下"),
            Figure(false, Pose(50f, 45f, 90f, 88f, 90f, DOWN, DOWN), Pose(50f, 45f, 90f, 88f, 90f, 5f, -85f),
                listOf(Equip.Line(35f, 104f, 65f, 104f, 3f)))),
    )

    private val byId = builtIn.associateBy { it.id }

    fun find(id: String, custom: List<CustomExercise>): Exercise? =
        byId[id] ?: custom.firstOrNull { it.id == id }?.toExercise()

    fun all(custom: List<CustomExercise>): List<Exercise> = builtIn + custom.map { it.toExercise() }
}

private fun String.splitList(): List<String> =
    split('、', ',', '，', '\n').map { it.trim() }.filter { it.isNotEmpty() }

fun CustomExercise.toExercise() = Exercise(
    id = id, zh = nameZh, en = nameEn,
    group = MuscleGroup.entries.firstOrNull { it.name == muscleGroup } ?: MuscleGroup.OTHER,
    equip = EquipType.entries.firstOrNull { it.name == equipment } ?: EquipType.OTHER,
    primary = primaryMuscles.splitList(), synergists = synergists.splitList(), antagonists = antagonists.splitList(),
    cues = cues.splitList(), figure = null, custom = true,
)

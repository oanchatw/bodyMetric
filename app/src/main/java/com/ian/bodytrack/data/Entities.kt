package com.ian.bodytrack.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** 一次布尺量測（單位 cm）。沒有量的欄位為 null。 */
@Serializable
@Entity(tableName = "measurements")
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** LocalDate.toEpochDay() */
    val epochDay: Long,
    val chest: Double? = null,
    val shoulderCirc: Double? = null,
    val waistNavel: Double? = null,
    val waistMin: Double? = null,
    /** 腹部最突出處 */
    val waistMax: Double? = null,
    val hip: Double? = null,
    val neck: Double? = null,
    val armFlexed: Double? = null,
    val armRelaxed: Double? = null,
    val forearm: Double? = null,
    val thigh: Double? = null,
    val calf: Double? = null,
    val bideltoid: Double? = null,
    val suprapubicPad: Double? = null,
    val note: String? = null,
)

/** Omron HBF-702T 匯出的一筆體組成。timestamp 為 epoch 毫秒（Asia/Taipei）。 */
@Serializable
@Entity(tableName = "body_comp")
data class BodyComp(
    @PrimaryKey val timestamp: Long,
    val weight: Double,
    val bodyFatPct: Double? = null,
    val fatMass: Double? = null,
    val visceral: Double? = null,
    val rmr: Double? = null,
    val smPct: Double? = null,
    val smKg: Double? = null,
    val smArms: Double? = null,
    val smTrunk: Double? = null,
    val smLegs: Double? = null,
    val subcutPct: Double? = null,
    val subcutArms: Double? = null,
    val subcutTrunk: Double? = null,
    val subcutLegs: Double? = null,
    val bmi: Double? = null,
    /** 資料來源：null/omron_csv = Omron CSV，其他為 Health Connect 的來源 App 套件名稱 */
    val source: String? = null,
) {
    val ffm: Double? get() = fatMass?.let { weight - it }
}

/** 骨架固定值與目標（只有一筆，id = 1）。 */
@Serializable
@Entity(tableName = "frame_profile")
data class FrameProfile(
    @PrimaryKey val id: Int = 1,
    val heightCm: Double? = null,
    val wristCm: Double? = null,
    val ankleCm: Double? = null,
    val biacromialCm: Double? = null,
    val pelvisCm: Double? = null,
    val elbowCm: Double? = null,
    val kneeCm: Double? = null,
    /** 出生年，用於脂肪夾體脂公式 */
    val birthYear: Int? = null,
    // 目標 A
    val tWeight: Double? = null,
    val tBodyFat: Double? = null,
    val tFfm: Double? = null,
    val tWaist: Double? = null,
    val tChest: Double? = null,
    val tShoulderCirc: Double? = null,
    val tHip: Double? = null,
    val tArm: Double? = null,
    val tForearm: Double? = null,
)

/** 量測欄位的中繼資料：表單、匯出、圖表共用。 */
enum class MeasureField(
    val key: String,
    val label: String,
    val group: String,
    val get: (Measurement) -> Double?,
) {
    WAIST_NAVEL("waist_navel", "腰圍（肚臍）", "軀幹", { it.waistNavel }),
    WAIST_MIN("waist_min", "腰圍（最細處）", "軀幹", { it.waistMin }),
    WAIST_MAX("waist_max", "腹部最突出處", "軀幹", { it.waistMax }),
    CHEST("chest", "胸圍", "軀幹", { it.chest }),
    SHOULDER("shoulder_circ", "肩圍", "軀幹", { it.shoulderCirc }),
    HIP("hip", "臀圍", "軀幹", { it.hip }),
    NECK("neck", "頸圍", "軀幹", { it.neck }),
    BIDELTOID("bideltoid", "三角肌寬（貼牆）", "軀幹", { it.bideltoid }),
    ARM_FLEXED("arm_flexed", "上臂（用力）", "四肢", { it.armFlexed }),
    ARM_RELAXED("arm_relaxed", "上臂（放鬆）", "四肢", { it.armRelaxed }),
    FOREARM("forearm", "前臂", "四肢", { it.forearm }),
    THIGH("thigh", "大腿", "四肢", { it.thigh }),
    CALF("calf", "小腿", "四肢", { it.calf }),
    SUPRAPUBIC("suprapubic_pad", "恥骨上脂肪墊（拉伸壓/不壓差）", "其他", { it.suprapubicPad });
}

fun Measurement.withValues(values: Map<MeasureField, Double?>): Measurement {
    fun v(f: MeasureField) = values[f]
    return copy(
        waistNavel = v(MeasureField.WAIST_NAVEL),
        waistMin = v(MeasureField.WAIST_MIN),
        waistMax = v(MeasureField.WAIST_MAX),
        chest = v(MeasureField.CHEST),
        shoulderCirc = v(MeasureField.SHOULDER),
        hip = v(MeasureField.HIP),
        neck = v(MeasureField.NECK),
        bideltoid = v(MeasureField.BIDELTOID),
        armFlexed = v(MeasureField.ARM_FLEXED),
        armRelaxed = v(MeasureField.ARM_RELAXED),
        forearm = v(MeasureField.FOREARM),
        thigh = v(MeasureField.THIGH),
        calf = v(MeasureField.CALF),
        suprapubicPad = v(MeasureField.SUPRAPUBIC),
    )
}

/** 脂肪夾量測（單位 cm，例如卡尺 25 mm 輸入 2.5），右側捏起，每處量 2–3 次取平均。 */
@Serializable
@Entity(tableName = "skinfolds")
data class Skinfold(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val chest: Double? = null,
    val abdomen: Double? = null,
    val thigh: Double? = null,
    val triceps: Double? = null,
    val subscapular: Double? = null,
    val suprailiac: Double? = null,
    val midaxillary: Double? = null,
    val suprapubic: Double? = null,
    val note: String? = null,
)

enum class SkinfoldSite(
    val key: String,
    val label: String,
    val howTo: String,
    val get: (Skinfold) -> Double?,
) {
    CHEST("chest", "胸部", "腋前線與乳頭連線的中點，斜向捏起", { it.chest }),
    ABDOMEN("abdomen", "腹部", "肚臍右側 2 cm，垂直捏起", { it.abdomen }),
    THIGH("thigh", "大腿", "大腿前側、髖部與膝蓋的中點，垂直捏起", { it.thigh }),
    TRICEPS("triceps", "三頭肌", "上臂後側、肩峰與手肘中點，垂直捏起", { it.triceps }),
    SUBSCAPULAR("subscapular", "肩胛下", "肩胛骨下角下方 1–2 cm，斜 45° 捏起", { it.subscapular }),
    SUPRAILIAC("suprailiac", "髂骨上", "腋中線上、髂嵴正上方，斜向捏起", { it.suprailiac }),
    MIDAXILLARY("midaxillary", "腋中線", "腋中線、胸骨劍突高度，垂直捏起", { it.midaxillary }),
    SUPRAPUBIC("suprapubic", "恥骨上", "陰莖根部正上方 2–3 cm 中線，垂直往上捏起", { it.suprapubic });
}

fun Skinfold.withValues(values: Map<SkinfoldSite, Double?>): Skinfold = copy(
    chest = values[SkinfoldSite.CHEST],
    abdomen = values[SkinfoldSite.ABDOMEN],
    thigh = values[SkinfoldSite.THIGH],
    triceps = values[SkinfoldSite.TRICEPS],
    subscapular = values[SkinfoldSite.SUBSCAPULAR],
    suprailiac = values[SkinfoldSite.SUPRAILIAC],
    midaxillary = values[SkinfoldSite.MIDAXILLARY],
    suprapubic = values[SkinfoldSite.SUPRAPUBIC],
)

/** 一組重訓紀錄。 */
@Serializable
@Entity(tableName = "workout_sets")
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val exerciseId: String,
    val weightKg: Double,
    val reps: Int,
    val rir: Int? = null,
    val warmup: Boolean = false,
    val note: String? = null,
    /** 建立時間（epoch 毫秒），用於排序組別 */
    val createdAt: Long = System.currentTimeMillis(),
)

/** 使用者自訂的動作。 */
@Serializable
@Entity(tableName = "custom_exercises")
data class CustomExercise(
    @PrimaryKey val id: String,
    val nameZh: String,
    val nameEn: String,
    val muscleGroup: String,
    val equipment: String,
    val primaryMuscles: String,
    val synergists: String,
    val antagonists: String,
    val cues: String,
)

/** 動作附上的使用者照片（content URI）。 */
@Serializable
@Entity(tableName = "exercise_photos")
data class ExercisePhoto(
    @PrimaryKey val exerciseId: String,
    val uri: String,
)

/** 進度照片（angle = front / side / back）。 */
@Serializable
@Entity(tableName = "progress_photos")
data class ProgressPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val angle: String,
    val uri: String,
)

/** InBody 770 結果（公斤、公分、%）。 */
@Serializable
@Entity(tableName = "inbody")
data class InBodyRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val weight: Double? = null,
    val smm: Double? = null,
    val bfm: Double? = null,
    val pbf: Double? = null,
    val ffm: Double? = null,
    val bmi: Double? = null,
    val vfa: Double? = null,
    val bmr: Double? = null,
    val tbw: Double? = null,
    val icw: Double? = null,
    val ecw: Double? = null,
    val ecwRatio: Double? = null,
    val protein: Double? = null,
    val mineral: Double? = null,
    val phaseAngle: Double? = null,
    val score: Double? = null,
    val leanRA: Double? = null,
    val leanLA: Double? = null,
    val leanTrunk: Double? = null,
    val leanRL: Double? = null,
    val leanLL: Double? = null,
    val fatRA: Double? = null,
    val fatLA: Double? = null,
    val fatTrunk: Double? = null,
    val fatRL: Double? = null,
    val fatLL: Double? = null,
    val note: String? = null,
)

/**
 * InBody 欄位定義：表單、OCR 關鍵字、匯出、圖表共用。
 * keywords 用來在辨識文字中找對應的行（中英文皆可）。
 */
enum class InBodyField(
    val key: String,
    val label: String,
    val unit: String,
    val group: String,
    val keywords: List<String>,
    val get: (InBodyRecord) -> Double?,
) {
    WEIGHT("weight", "體重", "kg", "主要", listOf("體重", "Weight"), { it.weight }),
    SMM("smm", "骨骼肌量", "kg", "主要", listOf("骨骼肌量", "骨骼肌重", "Skeletal Muscle Mass", "SMM"), { it.smm }),
    BFM("bfm", "體脂肪量", "kg", "主要", listOf("體脂肪量", "體脂肪重", "Body Fat Mass"), { it.bfm }),
    PBF("pbf", "體脂率", "%", "主要", listOf("體脂肪率", "體脂率", "Percent Body Fat", "PBF"), { it.pbf }),
    FFM("ffm", "去脂體重", "kg", "主要", listOf("去脂體重", "除脂體重", "Fat Free Mass", "FFM"), { it.ffm }),
    BMI("bmi", "BMI", "", "主要", listOf("BMI", "身體質量指數"), { it.bmi }),
    VFA("vfa", "內臟脂肪面積", "cm²", "主要", listOf("內臟脂肪面積", "內臟脂肪", "Visceral Fat Area", "Visceral Fat Level"), { it.vfa }),
    BMR("bmr", "基礎代謝率", "kcal", "主要", listOf("基礎代謝", "Basal Metabolic Rate", "BMR"), { it.bmr }),
    SCORE("score", "InBody 分數", "分", "主要", listOf("InBody分數", "InBody Score", "分數"), { it.score }),
    TBW("tbw", "總體水", "L", "水分與成分", listOf("身體總水", "總體水", "Total Body Water", "TBW"), { it.tbw }),
    ICW("icw", "細胞內水", "L", "水分與成分", listOf("細胞內水", "Intracellular Water", "ICW"), { it.icw }),
    ECW("ecw", "細胞外水", "L", "水分與成分", listOf("細胞外水", "Extracellular Water", "ECW"), { it.ecw }),
    ECW_RATIO("ecw_ratio", "ECW/TBW 比", "", "水分與成分", listOf("ECW/TBW", "細胞外水比率", "ECW Ratio"), { it.ecwRatio }),
    PROTEIN("protein", "蛋白質", "kg", "水分與成分", listOf("蛋白質", "Protein"), { it.protein }),
    MINERAL("mineral", "礦物質", "kg", "水分與成分", listOf("礦物質", "無機鹽", "Minerals", "Mineral"), { it.mineral }),
    PHASE("phase_angle", "相位角", "°", "水分與成分", listOf("相位角", "Phase Angle"), { it.phaseAngle }),
    LEAN_RA("lean_ra", "右手肌肉量", "kg", "分段肌肉", listOf("右上肢", "右手", "Right Arm"), { it.leanRA }),
    LEAN_LA("lean_la", "左手肌肉量", "kg", "分段肌肉", listOf("左上肢", "左手", "Left Arm"), { it.leanLA }),
    LEAN_TRUNK("lean_trunk", "軀幹肌肉量", "kg", "分段肌肉", listOf("軀幹", "Trunk"), { it.leanTrunk }),
    LEAN_RL("lean_rl", "右腳肌肉量", "kg", "分段肌肉", listOf("右下肢", "右腳", "Right Leg"), { it.leanRL }),
    LEAN_LL("lean_ll", "左腳肌肉量", "kg", "分段肌肉", listOf("左下肢", "左腳", "Left Leg"), { it.leanLL }),
    FAT_RA("fat_ra", "右手脂肪量", "kg", "分段脂肪", emptyList(), { it.fatRA }),
    FAT_LA("fat_la", "左手脂肪量", "kg", "分段脂肪", emptyList(), { it.fatLA }),
    FAT_TRUNK("fat_trunk", "軀幹脂肪量", "kg", "分段脂肪", emptyList(), { it.fatTrunk }),
    FAT_RL("fat_rl", "右腳脂肪量", "kg", "分段脂肪", emptyList(), { it.fatRL }),
    FAT_LL("fat_ll", "左腳脂肪量", "kg", "分段脂肪", emptyList(), { it.fatLL });
}

fun InBodyRecord.withValues(v: Map<InBodyField, Double?>): InBodyRecord = copy(
    weight = v[InBodyField.WEIGHT], smm = v[InBodyField.SMM], bfm = v[InBodyField.BFM], pbf = v[InBodyField.PBF],
    ffm = v[InBodyField.FFM], bmi = v[InBodyField.BMI], vfa = v[InBodyField.VFA], bmr = v[InBodyField.BMR],
    score = v[InBodyField.SCORE], tbw = v[InBodyField.TBW], icw = v[InBodyField.ICW], ecw = v[InBodyField.ECW],
    ecwRatio = v[InBodyField.ECW_RATIO], protein = v[InBodyField.PROTEIN], mineral = v[InBodyField.MINERAL],
    phaseAngle = v[InBodyField.PHASE],
    leanRA = v[InBodyField.LEAN_RA], leanLA = v[InBodyField.LEAN_LA], leanTrunk = v[InBodyField.LEAN_TRUNK],
    leanRL = v[InBodyField.LEAN_RL], leanLL = v[InBodyField.LEAN_LL],
    fatRA = v[InBodyField.FAT_RA], fatLA = v[InBodyField.FAT_LA], fatTrunk = v[InBodyField.FAT_TRUNK],
    fatRL = v[InBodyField.FAT_RL], fatLL = v[InBodyField.FAT_LL],
)

@Serializable
data class Backup(
    val version: Int = 2,
    val exportedAt: String,
    val frame: FrameProfile?,
    val measurements: List<Measurement>,
    val bodyComp: List<BodyComp>,
    val skinfolds: List<Skinfold> = emptyList(),
    val workoutSets: List<WorkoutSet> = emptyList(),
    val customExercises: List<CustomExercise> = emptyList(),
    val exercisePhotos: List<ExercisePhoto> = emptyList(),
    val progressPhotos: List<ProgressPhoto> = emptyList(),
    val inbody: List<InBodyRecord> = emptyList(),
)

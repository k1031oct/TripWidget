package com.example.data

enum class TripStage(
    val id: String,
    val label: String,
    val stepNumber: Int,
) {
    PRE_TRIP(id = "pre_trip", label = "前日", stepNumber = 1),
    AIRPORT(id = "airport", label = "空港", stepNumber = 2),
    POST_ARRIVAL(id = "post_arrival", label = "到着後", stepNumber = 3),
    PRE_MEETING(id = "pre_meeting", label = "会議前", stepNumber = 4),
    RETURN_TRIP(id = "return_trip", label = "帰路", stepNumber = 5);

    companion object {
        fun fromId(id: String?): TripStage? = entries.firstOrNull { it.id == id }
    }
}

data class TripDetailField(
    val label: String,
    val value: String,
    val isMonospace: Boolean = false,
)

data class TripStageContent(
    val stage: TripStage,
    val nextNeededTitle: String,
    val nextNeededSubtitle: String,
    val keyTimeLabel: String,
    val widgetSubLine: String,
    val details: List<TripDetailField>,
    val packingChecklist: List<String> = emptyList(),
    val qrPurpose: String,
    val qrSampleCode: String,
)

object SampleTripData {
    private val stageContents: Map<TripStage, TripStageContent> = mapOf(
        TripStage.PRE_TRIP to TripStageContent(
            stage = TripStage.PRE_TRIP,
            nextNeededTitle = "持ち物確認と出発時刻チェック",
            nextNeededSubtitle = "サンプル便 SM-001 の出発前に荷物を確認（DUMMY）",
            keyTimeLabel = "明日 09:30",
            widgetSubLine = "SM-001 HND→CTS / 持ち物4点",
            details = listOf(
                TripDetailField("便名 (SAMPLE)", "SM-001 / SAMPLE AIR (HND → CTS)", isMonospace = true),
                TripDetailField("出発時刻 (DUMMY)", "明日 09:30 出発（第2ターミナル想定）", isMonospace = true),
                TripDetailField("持ち物リスト", "社員証・充電器・折りたたみ傘・名刺（サンプル）"),
            ),
            packingChecklist = listOf(
                "社員証 / サンプル入館カード",
                "モバイル充電器・ケーブル",
                "折りたたみ傘",
                "名刺ケース（ダミー確認項目）",
            ),
            qrPurpose = "前日確認用ダミーQR（サンプル）",
            qrSampleCode = "DUMMY-PRETRIP-001",
        ),
        TripStage.AIRPORT to TripStageContent(
            stage = TripStage.AIRPORT,
            nextNeededTitle = "保安検査通過 → GATE 12B へ",
            nextNeededSubtitle = "08:40 締切までに通過し、搭乗用ダミーQRを提示",
            keyTimeLabel = "締切 08:40",
            widgetSubLine = "GATE 12B / 座席 14A / SM-001",
            details = listOf(
                TripDetailField("保安検査締切", "08:40 まで（20分前締切想定）", isMonospace = true),
                TripDetailField("搭乗口 (SAMPLE)", "GATE 12B", isMonospace = true),
                TripDetailField("座席 (SAMPLE)", "14A（窓側・ダミー）", isMonospace = true),
                TripDetailField("便名 (SAMPLE)", "SM-001 / 09:30 発", isMonospace = true),
            ),
            qrPurpose = "搭乗ゲート用ダミーQR（サンプル）",
            qrSampleCode = "DUMMY-BOARDING-12B-14A",
        ),
        TripStage.POST_ARRIVAL to TripStageContent(
            stage = TripStage.POST_ARRIVAL,
            nextNeededTitle = "ホテルフロントでチェックイン",
            nextNeededSubtitle = "15:00 から手続き可能・チェックイン用ダミーQRを提示",
            keyTimeLabel = "15:00 IN",
            widgetSubLine = "サンプルシティホテル駅前",
            details = listOf(
                TripDetailField("宿泊先 (SAMPLE)", "サンプルシティホテル駅前（架空）"),
                TripDetailField("チェックイン", "15:00〜 チェックイン開始", isMonospace = true),
                TripDetailField("フロントメモ", "チェックイン端末にダミーQRをかざす想定"),
            ),
            qrPurpose = "ホテルチェックイン用ダミーQR（サンプル）",
            qrSampleCode = "DUMMY-HOTEL-CHECKIN-00",
        ),
        TripStage.PRE_MEETING to TripStageContent(
            stage = TripStage.PRE_MEETING,
            nextNeededTitle = "サンプルタワー 8F 会議室B へ移動",
            nextNeededSubtitle = "16:00 開始（10分前の 15:50 到着目安）",
            keyTimeLabel = "16:00 開始",
            widgetSubLine = "サンプルタワー 8F 会議室B",
            details = listOf(
                TripDetailField("場所 (SAMPLE)", "サンプルタワー 8F 会議室B（架空）"),
                TripDetailField("開始時刻", "16:00 開始（15:50 集合目安）", isMonospace = true),
                TripDetailField("入館メモ", "1F 受付でダミー来館サンプル画面を確認"),
            ),
            qrPurpose = "来館受付用ダミーQR（サンプル）",
            qrSampleCode = "DUMMY-MEETING-8F-ROOMB",
        ),
        TripStage.RETURN_TRIP to TripStageContent(
            stage = TripStage.RETURN_TRIP,
            nextNeededTitle = "帰路便 SM-002 搭乗（GATE 05A）",
            nextNeededSubtitle = "19:45 出発・帰路搭乗用ダミーQRを準備",
            keyTimeLabel = "19:45 発",
            widgetSubLine = "SM-002 CTS→HND / GATE 05A",
            details = listOf(
                TripDetailField("帰路便 (SAMPLE)", "SM-002 / SAMPLE AIR (CTS → HND)", isMonospace = true),
                TripDetailField("出発時刻", "19:45 出発（保安検査 19:25 締切）", isMonospace = true),
                TripDetailField("搭乗口 / 座席", "GATE 05A / 座席 09C（ダミー）", isMonospace = true),
            ),
            qrPurpose = "帰路便搭乗用ダミーQR（サンプル）",
            qrSampleCode = "DUMMY-RETURN-SM002-09C",
        ),
    )

    fun contentFor(stage: TripStage): TripStageContent =
        stageContents.getValue(stage)
}

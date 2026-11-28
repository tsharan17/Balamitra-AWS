package com.balamitra.data.model

data class AnganwadiWorker(
    val workerId: String,
    val name: String,
    val role: String = "Anganwadi Worker (AWW)",
    val centerCode: String,
    val centerName: String,
    val sector: String,
    val mandal: String,
    val district: String,
    val state: String,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val ashaWorkerName: String = "",
    val phoneNumber: String = ""
)

data class CenterDailyStatus(
    val isOpenToday: Boolean = true,
    val registeredChildrenCount: Int = 0,
    val morningAttendanceCount: Int = 0,
    val hotCookedMealDistributed: Boolean = true,
    val mealMenu: String = "",
    val thrDistributionDay: String = "",
    val gpsGeotagged: Boolean = false
)

/** SYNTHETIC demo worker. The centre code matches the synthetic data on the cloud dashboard. */
object DefaultWorkerSession {
    val defaultWorker = AnganwadiWorker(
        workerId = "demo-worker",
        name = "Demo worker (synthetic)",
        centerCode = "AWC-SHB-01",
        centerName = "Demo Anganwadi Centre 1",
        sector = "Shamshabad (synthetic)",
        mandal = "Shamshabad",
        district = "Ranga Reddy (synthetic)",
        state = "Telangana"
    )

    val defaultDailyStatus = CenterDailyStatus()
}

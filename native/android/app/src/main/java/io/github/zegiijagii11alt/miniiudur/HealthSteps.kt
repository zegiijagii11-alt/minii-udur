package io.github.zegiijagii11alt.miniiudur

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.Period

/**
 * Алхмыг Health Connect-оос уншина (Samsung Health / цагны тоолсон алхам — давхардлыг Health Connect өөрөө арилгана).
 * Өдөр бүрийн нийт дүн нь Samsung Health-тэй адил гарна. Health Connect байхгүй бол StepCounter (утасны мэдрэгч) ажиллана.
 */
object HealthSteps {
    const val PKG = "com.google.android.apps.healthdata"
    val READ: String = HealthPermission.getReadPermission(StepsRecord::class)
    const val BG: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

    fun interface Cb { fun done(res: JSONObject?) }

    /** 3 = бэлэн, 2 = Health Connect-ийг суулгах/шинэчлэх хэрэгтэй, 1 = энэ утсанд боломжгүй */
    @JvmStatic
    fun status(c: Context): Int =
        if (Build.VERSION.SDK_INT < 28) 1 else try { HealthConnectClient.getSdkStatus(c, PKG) } catch (e: Throwable) { 1 }

    @JvmStatic
    fun on(c: Context): Boolean = c.getSharedPreferences(StepCounter.P, Context.MODE_PRIVATE).getBoolean("hc", false)

    /** Зөвшөөрөл асуух цонхны Intent (алхам + боломжтой бол арын уншилт). */
    @JvmStatic
    fun permIntent(c: Context, bg: Boolean): Intent {
        val perms = if (bg) setOf(READ, BG) else setOf(READ)
        return PermissionController.createRequestPermissionResultContract(PKG).createIntent(c, perms)
    }

    /** Зөвшөөрөл, арын уншилтын боломжийг шалгана: {granted, bg, bgAvail} */
    @JvmStatic
    fun check(c: Context, cb: Cb) {
        if (status(c) != HealthConnectClient.SDK_AVAILABLE) { cb.done(null); return }
        CoroutineScope(Dispatchers.IO).launch {
            val r = try {
                val cl = HealthConnectClient.getOrCreate(c, PKG)
                val g = cl.permissionController.getGrantedPermissions()
                val bgAvail = cl.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
                        HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
                JSONObject().put("granted", g.contains(READ)).put("bg", g.contains(BG)).put("bgAvail", bgAvail)
            } catch (e: Throwable) { null }
            cb.done(r)
        }
    }

    /**
     * Сүүлийн [days] өдрийн алхмыг өдөр бүрээр уншиж StepCounter-ийн хадгалалтад бичнэ (өмнөх мэдрэгчийн тоог дарна).
     * Амжилттай бол {date: n} буцаана, болохгүй бол null.
     */
    @JvmStatic
    fun read(c: Context, days: Int, cb: Cb) {
        if (status(c) != HealthConnectClient.SDK_AVAILABLE) { cb.done(null); return }
        CoroutineScope(Dispatchers.IO).launch {
            val out = try {
                val cl = HealthConnectClient.getOrCreate(c, PKG)
                val start = LocalDate.now().minusDays((days - 1).toLong()).atStartOfDay()
                val end = LocalDate.now().plusDays(1).atStartOfDay()
                val res = cl.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
                val o = JSONObject()
                for (b in res) {
                    val n = b.result[StepsRecord.COUNT_TOTAL] ?: continue
                    o.put(b.startTime.toLocalDate().toString(), n)
                }
                StepCounter.putHc(c, o)
                o
            } catch (e: Throwable) { null }
            cb.done(out)
        }
    }
}

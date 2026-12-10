package com.healthconnectexercise

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.RemoteException
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.BaseActivityEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableArray
import com.facebook.react.bridge.ReadableType
import com.facebook.react.bridge.WritableArray
import java.io.IOException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HealthConnectExerciseModule(reactContext: ReactApplicationContext) :
  NativeHealthConnectExerciseSpec(reactContext) {

  private val moduleScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val permissionContract = PermissionController.createRequestPermissionResultContract()
  private var permissionPromise: Promise? = null

  private val permissionResultListener = object : BaseActivityEventListener() {
    override fun onActivityResult(
      activity: Activity?,
      requestCode: Int,
      resultCode: Int,
      data: Intent?,
    ) {
      if (requestCode != PERMISSION_REQUEST_CODE) return
      val promise = permissionPromise ?: return
      permissionPromise = null

      try {
        val grantedPermissions = permissionContract.parseResult(resultCode, data)
        val grantedTypes = HealthConnectDataType.entries.filter {
          it.permission in grantedPermissions
        }
        promise.resolve(HealthConnectDataType.toJsArray(grantedTypes))
      } catch (error: Exception) {
        rejectPromise(promise, error)
      }
    }
  }

  init {
    reactContext.addActivityEventListener(permissionResultListener)
  }

  override fun getSdkStatus(promise: Promise) {
    try {
      promise.resolve(currentSdkStatus())
    } catch (error: Exception) {
      rejectPromise(promise, error)
    }
  }

  override fun getGrantedPermissions(promise: Promise) {
    execute(promise) {
      val granted = getClient().permissionController.getGrantedPermissions()
      HealthConnectDataType.toJsArray(
        HealthConnectDataType.entries.filter { it.permission in granted },
      )
    }
  }

  override fun requestPermissions(types: ReadableArray, promise: Promise) {
    moduleScope.launch {
      if (permissionPromise != null) {
        promise.reject("E_BUSY", "A Health Connect permission request is already in progress.")
        return@launch
      }

      val activity = currentActivity
      if (activity == null) {
        promise.reject("E_NO_ACTIVITY", "A foreground Android Activity is required.")
        return@launch
      }

      try {
        val requestedTypes = parseTypes(types, allowExercise = true)
        if (requestedTypes.isEmpty()) {
          throw IllegalArgumentException("At least one permission type is required.")
        }
        ensureAvailable()

        permissionPromise = promise
        val permissions = requestedTypes.map { it.permission }.toSet()
        val intent = permissionContract.createIntent(activity, permissions)
        activity.startActivityForResult(intent, PERMISSION_REQUEST_CODE)
      } catch (error: Exception) {
        permissionPromise = null
        rejectPromise(promise, error)
      }
    }
  }

  override fun listSessions(
    startTime: String,
    endTime: String,
    pageSize: Double,
    ascending: Boolean,
    pageToken: String?,
    promise: Promise,
  ) {
    val timeRange = try {
      createTimeRange(startTime, endTime)
    } catch (error: Exception) {
      rejectPromise(promise, error)
      return
    }
    val nativePageSize = try {
      validatePageSize(pageSize)
    } catch (error: Exception) {
      rejectPromise(promise, error)
      return
    }

    execute(promise) {
      val response = getClient().readRecords(
        ReadRecordsRequest(
          recordType = ExerciseSessionRecord::class,
          timeRangeFilter = timeRange,
          ascendingOrder = ascending,
          pageSize = nativePageSize,
          pageToken = pageToken,
        ),
      )
      Arguments.createMap().apply {
        putArray("sessions", response.records.toSessionArray())
        putString("nextPageToken", response.pageToken)
      }
    }
  }

  override fun getSessionDetails(
    recordId: String,
    dataTypes: ReadableArray,
    promise: Promise,
  ) {
    if (recordId.isBlank()) {
      promise.reject("E_INVALID_ARGUMENT", "recordId must not be blank.")
      return
    }
    val requestedTypes = try {
      parseTypes(dataTypes, allowExercise = false).distinct()
    } catch (error: Exception) {
      rejectPromise(promise, error)
      return
    }

    execute(promise) {
      val client = getClient()
      val session = client.readRecord(ExerciseSessionRecord::class, recordId).record
      val timeRange = TimeRangeFilter.between(session.startTime, session.endTime)
      var steps = Arguments.createArray()
      var distance = Arguments.createArray()
      var calories = Arguments.createArray()
      var heartRate = Arguments.createArray()

      requestedTypes.forEach { type ->
        when (type) {
          HealthConnectDataType.STEPS -> {
            steps = readAllRecords(client, StepsRecord::class, timeRange).toStepsArray()
          }
          HealthConnectDataType.DISTANCE -> {
            distance = readAllRecords(client, DistanceRecord::class, timeRange).toDistanceArray()
          }
          HealthConnectDataType.TOTAL_CALORIES -> {
            calories = readAllRecords(
              client,
              TotalCaloriesBurnedRecord::class,
              timeRange,
            ).toCaloriesArray()
          }
          HealthConnectDataType.HEART_RATE -> {
            heartRate = readAllRecords(client, HeartRateRecord::class, timeRange).toHeartRateArray()
          }
          HealthConnectDataType.EXERCISE -> Unit
        }
      }

      Arguments.createMap().apply {
        putMap("session", session.toWritableMap())
        putArray("steps", steps)
        putArray("distance", distance)
        putArray("totalCaloriesBurned", calories)
        putArray("heartRate", heartRate)
      }
    }
  }

  override fun openSettings(promise: Promise) {
    moduleScope.launch {
      val activity = currentActivity
      if (activity == null) {
        promise.reject("E_NO_ACTIVITY", "A foreground Android Activity is required.")
        return@launch
      }

      try {
        activity.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
        promise.resolve(null)
      } catch (error: ActivityNotFoundException) {
        promise.reject("E_SETTINGS", "Health Connect settings could not be opened.", error)
      } catch (error: Exception) {
        rejectPromise(promise, error)
      }
    }
  }

  override fun invalidate() {
    permissionPromise?.reject("E_CANCELLED", "The native module was destroyed.")
    permissionPromise = null
    reactApplicationContext.removeActivityEventListener(permissionResultListener)
    moduleScope.cancel()
    super.invalidate()
  }

  private fun execute(promise: Promise, block: suspend () -> Any) {
    moduleScope.launch {
      try {
        promise.resolve(withContext(Dispatchers.IO) { block() })
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        rejectPromise(promise, error)
      }
    }
  }

  private fun currentSdkStatus(): String =
    when (HealthConnectClient.getSdkStatus(reactApplicationContext)) {
      HealthConnectClient.SDK_AVAILABLE -> "available"
      HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "updateRequired"
      else -> "unavailable"
    }

  private fun getClient(): HealthConnectClient {
    ensureAvailable()
    return HealthConnectClient.getOrCreate(reactApplicationContext)
  }

  private fun ensureAvailable() {
    when (currentSdkStatus()) {
      "available" -> Unit
      "updateRequired" -> throw ModuleException(
        "E_UPDATE_REQUIRED",
        "Health Connect is not installed or needs to be updated.",
      )
      else -> throw ModuleException(
        "E_SDK_UNAVAILABLE",
        "Health Connect is unavailable on this device or Android version.",
      )
    }
  }

  private fun parseTypes(
    values: ReadableArray,
    allowExercise: Boolean,
  ): List<HealthConnectDataType> = buildList {
    for (index in 0 until values.size()) {
      if (values.getType(index) != ReadableType.String) {
        throw IllegalArgumentException("Permission types must be strings.")
      }
      val value = values.getString(index)
      val type = HealthConnectDataType.fromJsValue(value)
      if (!allowExercise && type == HealthConnectDataType.EXERCISE) {
        throw IllegalArgumentException("exercise is not a session detail data type.")
      }
      add(type)
    }
  }

  private fun createTimeRange(startTime: String, endTime: String): TimeRangeFilter {
    val start = parseInstant(startTime, "startTime")
    val end = parseInstant(endTime, "endTime")
    if (!start.isBefore(end)) {
      throw IllegalArgumentException("startTime must be before endTime.")
    }
    return TimeRangeFilter.between(start, end)
  }

  private fun parseInstant(value: String, field: String): Instant = try {
    OffsetDateTime.parse(value).toInstant()
  } catch (error: DateTimeParseException) {
    throw IllegalArgumentException(
      "$field must be an ISO-8601 date-time with Z or an explicit UTC offset.",
      error,
    )
  }

  private fun validatePageSize(value: Double): Int {
    if (!value.isFinite() || value < 1 || value > 1000 || value % 1.0 != 0.0) {
      throw IllegalArgumentException("pageSize must be an integer between 1 and 1000.")
    }
    return value.toInt()
  }

  private suspend fun <T : Record> readAllRecords(
    client: HealthConnectClient,
    recordType: KClass<T>,
    timeRange: TimeRangeFilter,
  ): List<T> {
    val records = mutableListOf<T>()
    var pageToken: String? = null
    do {
      val response = client.readRecords(
        ReadRecordsRequest(
          recordType = recordType,
          timeRangeFilter = timeRange,
          pageSize = DETAILS_PAGE_SIZE,
          pageToken = pageToken,
        ),
      )
      records.addAll(response.records)
      pageToken = response.pageToken
    } while (pageToken != null)
    return records
  }

  private fun rejectPromise(promise: Promise, error: Exception) {
    when (error) {
      is ModuleException -> promise.reject(error.code, error.message, error)
      is SecurityException -> promise.reject(
        "E_PERMISSION",
        "The required Health Connect read permission was not granted.",
        error,
      )
      is IllegalArgumentException -> promise.reject("E_INVALID_ARGUMENT", error.message, error)
      is IOException, is RemoteException -> promise.reject(
        "E_READ",
        "Health Connect could not read the requested data.",
        error,
      )
      else -> promise.reject("E_INTERNAL", error.message ?: "Health Connect operation failed.", error)
    }
  }

  private class ModuleException(val code: String, message: String) : Exception(message)

  companion object {
    const val NAME = NativeHealthConnectExerciseSpec.NAME
    private const val PERMISSION_REQUEST_CODE = 7319
    private const val DETAILS_PAGE_SIZE = 1000
  }
}

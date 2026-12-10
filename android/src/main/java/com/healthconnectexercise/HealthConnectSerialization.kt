package com.healthconnectexercise

import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.WritableArray
import com.facebook.react.bridge.WritableMap
import java.time.Instant
import java.time.ZoneOffset

private val exerciseTypeNames = mapOf(
  ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT to "OTHER_WORKOUT",
  ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON to "BADMINTON",
  ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL to "BASEBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL to "BASKETBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_BIKING to "BIKING",
  ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY to "BIKING_STATIONARY",
  ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP to "BOOT_CAMP",
  ExerciseSessionRecord.EXERCISE_TYPE_BOXING to "BOXING",
  ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS to "CALISTHENICS",
  ExerciseSessionRecord.EXERCISE_TYPE_CRICKET to "CRICKET",
  ExerciseSessionRecord.EXERCISE_TYPE_DANCING to "DANCING",
  ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL to "ELLIPTICAL",
  ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS to "EXERCISE_CLASS",
  ExerciseSessionRecord.EXERCISE_TYPE_FENCING to "FENCING",
  ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN to "FOOTBALL_AMERICAN",
  ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN to "FOOTBALL_AUSTRALIAN",
  ExerciseSessionRecord.EXERCISE_TYPE_FRISBEE_DISC to "FRISBEE_DISC",
  ExerciseSessionRecord.EXERCISE_TYPE_GOLF to "GOLF",
  ExerciseSessionRecord.EXERCISE_TYPE_GUIDED_BREATHING to "GUIDED_BREATHING",
  ExerciseSessionRecord.EXERCISE_TYPE_GYMNASTICS to "GYMNASTICS",
  ExerciseSessionRecord.EXERCISE_TYPE_HANDBALL to "HANDBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to "HIGH_INTENSITY_INTERVAL_TRAINING",
  ExerciseSessionRecord.EXERCISE_TYPE_HIKING to "HIKING",
  ExerciseSessionRecord.EXERCISE_TYPE_ICE_HOCKEY to "ICE_HOCKEY",
  ExerciseSessionRecord.EXERCISE_TYPE_ICE_SKATING to "ICE_SKATING",
  ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS to "MARTIAL_ARTS",
  ExerciseSessionRecord.EXERCISE_TYPE_PADDLING to "PADDLING",
  ExerciseSessionRecord.EXERCISE_TYPE_PARAGLIDING to "PARAGLIDING",
  ExerciseSessionRecord.EXERCISE_TYPE_PILATES to "PILATES",
  ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL to "RACQUETBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING to "ROCK_CLIMBING",
  ExerciseSessionRecord.EXERCISE_TYPE_ROLLER_HOCKEY to "ROLLER_HOCKEY",
  ExerciseSessionRecord.EXERCISE_TYPE_ROWING to "ROWING",
  ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE to "ROWING_MACHINE",
  ExerciseSessionRecord.EXERCISE_TYPE_RUGBY to "RUGBY",
  ExerciseSessionRecord.EXERCISE_TYPE_RUNNING to "RUNNING",
  ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL to "RUNNING_TREADMILL",
  ExerciseSessionRecord.EXERCISE_TYPE_SAILING to "SAILING",
  ExerciseSessionRecord.EXERCISE_TYPE_SCUBA_DIVING to "SCUBA_DIVING",
  ExerciseSessionRecord.EXERCISE_TYPE_SKATING to "SKATING",
  ExerciseSessionRecord.EXERCISE_TYPE_SKIING to "SKIING",
  ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING to "SNOWBOARDING",
  ExerciseSessionRecord.EXERCISE_TYPE_SNOWSHOEING to "SNOWSHOEING",
  ExerciseSessionRecord.EXERCISE_TYPE_SOCCER to "SOCCER",
  ExerciseSessionRecord.EXERCISE_TYPE_SOFTBALL to "SOFTBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_SQUASH to "SQUASH",
  ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING to "STAIR_CLIMBING",
  ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE to "STAIR_CLIMBING_MACHINE",
  ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING to "STRENGTH_TRAINING",
  ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING to "STRETCHING",
  ExerciseSessionRecord.EXERCISE_TYPE_SURFING to "SURFING",
  ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "SWIMMING_OPEN_WATER",
  ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL to "SWIMMING_POOL",
  ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS to "TABLE_TENNIS",
  ExerciseSessionRecord.EXERCISE_TYPE_TENNIS to "TENNIS",
  ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL to "VOLLEYBALL",
  ExerciseSessionRecord.EXERCISE_TYPE_WALKING to "WALKING",
  ExerciseSessionRecord.EXERCISE_TYPE_WATER_POLO to "WATER_POLO",
  ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING to "WEIGHTLIFTING",
  ExerciseSessionRecord.EXERCISE_TYPE_WHEELCHAIR to "WHEELCHAIR",
  ExerciseSessionRecord.EXERCISE_TYPE_YOGA to "YOGA",
)

private fun Metadata.toWritableMap(): WritableMap = Arguments.createMap().apply {
  putString("id", id)
  putString("dataOrigin", dataOrigin.packageName)
  putString("lastModifiedTime", lastModifiedTime.toString())
  putString("clientRecordId", clientRecordId)
  putDouble("clientRecordVersion", clientRecordVersion.toDouble())
  putInt("recordingMethod", recordingMethod)
}

private fun WritableMap.putIntervalFields(
  startTime: Instant,
  startZoneOffset: ZoneOffset?,
  endTime: Instant,
  endZoneOffset: ZoneOffset?,
  metadata: Metadata,
) {
  putString("startTime", startTime.toString())
  putString("startZoneOffset", startZoneOffset?.toString())
  putString("endTime", endTime.toString())
  putString("endZoneOffset", endZoneOffset?.toString())
  putMap("metadata", metadata.toWritableMap())
}

private fun WritableMap.putIntervalFields(record: ExerciseSessionRecord) = putIntervalFields(
  record.startTime,
  record.startZoneOffset,
  record.endTime,
  record.endZoneOffset,
  record.metadata,
)

private fun WritableMap.putIntervalFields(record: StepsRecord) = putIntervalFields(
  record.startTime,
  record.startZoneOffset,
  record.endTime,
  record.endZoneOffset,
  record.metadata,
)

private fun WritableMap.putIntervalFields(record: DistanceRecord) = putIntervalFields(
  record.startTime,
  record.startZoneOffset,
  record.endTime,
  record.endZoneOffset,
  record.metadata,
)

private fun WritableMap.putIntervalFields(record: TotalCaloriesBurnedRecord) = putIntervalFields(
  record.startTime,
  record.startZoneOffset,
  record.endTime,
  record.endZoneOffset,
  record.metadata,
)

private fun WritableMap.putIntervalFields(record: HeartRateRecord) = putIntervalFields(
  record.startTime,
  record.startZoneOffset,
  record.endTime,
  record.endZoneOffset,
  record.metadata,
)

internal fun ExerciseSessionRecord.toWritableMap(): WritableMap = Arguments.createMap().apply {
  putIntervalFields(this@toWritableMap)
  putInt("exerciseType", exerciseType)
  putString("exerciseTypeName", exerciseTypeNames[exerciseType] ?: "UNKNOWN")
  putString("title", title)
  putString("notes", notes)
}

internal fun List<ExerciseSessionRecord>.toSessionArray(): WritableArray =
  Arguments.createArray().apply {
    this@toSessionArray.forEach { pushMap(it.toWritableMap()) }
  }

internal fun List<StepsRecord>.toStepsArray(): WritableArray = Arguments.createArray().apply {
  this@toStepsArray.forEach { record ->
    pushMap(
      Arguments.createMap().apply {
        putIntervalFields(record)
        putDouble("count", record.count.toDouble())
      },
    )
  }
}

internal fun List<DistanceRecord>.toDistanceArray(): WritableArray =
  Arguments.createArray().apply {
    this@toDistanceArray.forEach { record ->
      pushMap(
        Arguments.createMap().apply {
          putIntervalFields(record)
          putDouble("meters", record.distance.inMeters)
        },
      )
    }
  }

internal fun List<TotalCaloriesBurnedRecord>.toCaloriesArray(): WritableArray =
  Arguments.createArray().apply {
    this@toCaloriesArray.forEach { record ->
      pushMap(
        Arguments.createMap().apply {
          putIntervalFields(record)
          putDouble("kilocalories", record.energy.inKilocalories)
        },
      )
    }
  }

internal fun List<HeartRateRecord>.toHeartRateArray(): WritableArray =
  Arguments.createArray().apply {
    this@toHeartRateArray.forEach { record ->
      pushMap(
        Arguments.createMap().apply {
          putIntervalFields(record)
          putArray(
            "samples",
            Arguments.createArray().apply {
              record.samples.forEach { sample ->
                pushMap(
                  Arguments.createMap().apply {
                    putString("time", sample.time.toString())
                    putDouble("beatsPerMinute", sample.beatsPerMinute.toDouble())
                  },
                )
              }
            },
          )
        },
      )
    }
  }

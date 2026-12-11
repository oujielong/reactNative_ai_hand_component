package com.healthconnectexercise

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord

internal enum class HealthConnectDataType(
  val jsValue: String,
  val permission: String,
) {
  EXERCISE(
    "exercise",
    HealthPermission.getReadPermission(ExerciseSessionRecord::class),
  ),
  STEPS(
    "steps",
    HealthPermission.getReadPermission(StepsRecord::class),
  ),
  DISTANCE(
    "distance",
    HealthPermission.getReadPermission(DistanceRecord::class),
  ),
  TOTAL_CALORIES(
    "totalCalories",
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
  ),
  HEART_RATE(
    "heartRate",
    HealthPermission.getReadPermission(HeartRateRecord::class),
  );

  companion object {
    fun fromJsValue(value: String): HealthConnectDataType =
      entries.find { it.jsValue == value }
        ?: throw IllegalArgumentException("Unsupported Health Connect data type: $value")

    fun toJsArray(types: Iterable<HealthConnectDataType>) =
      com.facebook.react.bridge.Arguments.createArray().apply {
        types.forEach { pushString(it.jsValue) }
      }
  }
}

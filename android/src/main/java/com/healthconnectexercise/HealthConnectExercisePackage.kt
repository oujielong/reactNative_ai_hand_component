package com.healthconnectexercise

import com.facebook.react.BaseReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.model.ReactModuleInfo
import com.facebook.react.module.model.ReactModuleInfoProvider

class HealthConnectExercisePackage : BaseReactPackage() {
  override fun getModule(name: String, reactContext: ReactApplicationContext): NativeModule? {
    return if (name == HealthConnectExerciseModule.NAME) {
      HealthConnectExerciseModule(reactContext)
    } else {
      null
    }
  }

  override fun getReactModuleInfoProvider() = ReactModuleInfoProvider {
    mapOf(
      HealthConnectExerciseModule.NAME to ReactModuleInfo(
        HealthConnectExerciseModule.NAME,
        HealthConnectExerciseModule::class.java.name,
        false,
        false,
        false,
        true,
      )
    )
  }
}

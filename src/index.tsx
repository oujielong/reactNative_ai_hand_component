import { Platform } from 'react-native';
import NativeHealthConnectExercise, {
  type Spec,
} from './NativeHealthConnectExercise';
import type {
  ExerciseDataType,
  ExerciseSessionDetails,
  ExerciseSessionPage,
  HealthPermission,
  SdkStatus,
} from './NativeHealthConnectExercise';

export type {
  DistanceRecord,
  ExerciseDataType,
  ExerciseSession,
  ExerciseSessionDetails,
  ExerciseSessionPage,
  HealthPermission,
  HeartRateRecord,
  HeartRateSample,
  RecordMetadata,
  SdkStatus,
  StepsRecord,
  TotalCaloriesBurnedRecord,
} from './NativeHealthConnectExercise';

export type ListSessionsOptions = {
  startTime: string;
  endTime: string;
  pageSize?: number;
  ascending?: boolean;
  pageToken?: string | null;
};

const DEFAULT_DATA_TYPES: ReadonlyArray<ExerciseDataType> = [
  'steps',
  'distance',
  'totalCalories',
  'heartRate',
];

function getNativeModule(): Spec {
  if (Platform.OS !== 'android') {
    const error = new Error(
      'react-native-health-connect-exercise only supports Android.'
    ) as Error & { code: string };
    error.code = 'E_UNSUPPORTED_PLATFORM';
    throw error;
  }

  if (NativeHealthConnectExercise == null) {
    const error = new Error(
      'HealthConnectExercise TurboModule is unavailable. Rebuild the app and verify autolinking.'
    ) as Error & { code: string };
    error.code = 'E_MODULE_NOT_LINKED';
    throw error;
  }

  return NativeHealthConnectExercise;
}

export async function getSdkStatus(): Promise<SdkStatus> {
  return (await getNativeModule().getSdkStatus()) as SdkStatus;
}

export async function getGrantedPermissions(): Promise<HealthPermission[]> {
  return (await getNativeModule().getGrantedPermissions()) as HealthPermission[];
}

export async function requestPermissions(
  types: ReadonlyArray<HealthPermission>
): Promise<HealthPermission[]> {
  return (await getNativeModule().requestPermissions(
    types
  )) as HealthPermission[];
}

export async function listSessions(
  options: ListSessionsOptions
): Promise<ExerciseSessionPage> {
  return getNativeModule().listSessions(
    options.startTime,
    options.endTime,
    options.pageSize ?? 50,
    options.ascending ?? false,
    options.pageToken ?? null
  );
}

export async function getSessionDetails(
  recordId: string,
  dataTypes: ReadonlyArray<ExerciseDataType> = DEFAULT_DATA_TYPES
): Promise<ExerciseSessionDetails> {
  return getNativeModule().getSessionDetails(recordId, dataTypes);
}

export async function openSettings(): Promise<void> {
  return getNativeModule().openSettings();
}

import { TurboModuleRegistry, type TurboModule } from 'react-native';

export type SdkStatus = 'available' | 'unavailable' | 'updateRequired';

export type HealthPermission =
  'exercise' | 'steps' | 'distance' | 'totalCalories' | 'heartRate';

export type ExerciseDataType = Exclude<HealthPermission, 'exercise'>;

export type RecordMetadata = {
  id: string;
  dataOrigin: string;
  lastModifiedTime: string;
  clientRecordId: string | null;
  clientRecordVersion: number;
  recordingMethod: number;
};

export type ExerciseSession = {
  startTime: string;
  startZoneOffset: string | null;
  endTime: string;
  endZoneOffset: string | null;
  exerciseType: number;
  exerciseTypeName: string;
  title: string | null;
  notes: string | null;
  metadata: RecordMetadata;
};

export type ExerciseSessionPage = {
  sessions: ReadonlyArray<ExerciseSession>;
  nextPageToken: string | null;
};

export type StepsRecord = {
  startTime: string;
  startZoneOffset: string | null;
  endTime: string;
  endZoneOffset: string | null;
  count: number;
  metadata: RecordMetadata;
};

export type DistanceRecord = {
  startTime: string;
  startZoneOffset: string | null;
  endTime: string;
  endZoneOffset: string | null;
  meters: number;
  metadata: RecordMetadata;
};

export type TotalCaloriesBurnedRecord = {
  startTime: string;
  startZoneOffset: string | null;
  endTime: string;
  endZoneOffset: string | null;
  kilocalories: number;
  metadata: RecordMetadata;
};

export type HeartRateSample = {
  time: string;
  beatsPerMinute: number;
};

export type HeartRateRecord = {
  startTime: string;
  startZoneOffset: string | null;
  endTime: string;
  endZoneOffset: string | null;
  samples: ReadonlyArray<HeartRateSample>;
  metadata: RecordMetadata;
};

export type ExerciseSessionDetails = {
  session: ExerciseSession;
  steps: ReadonlyArray<StepsRecord>;
  distance: ReadonlyArray<DistanceRecord>;
  totalCaloriesBurned: ReadonlyArray<TotalCaloriesBurnedRecord>;
  heartRate: ReadonlyArray<HeartRateRecord>;
};

export interface Spec extends TurboModule {
  getSdkStatus(): Promise<string>;
  getGrantedPermissions(): Promise<ReadonlyArray<string>>;
  requestPermissions(
    types: ReadonlyArray<string>
  ): Promise<ReadonlyArray<string>>;
  listSessions(
    startTime: string,
    endTime: string,
    pageSize: number,
    ascending: boolean,
    pageToken: string | null
  ): Promise<ExerciseSessionPage>;
  getSessionDetails(
    recordId: string,
    dataTypes: ReadonlyArray<string>
  ): Promise<ExerciseSessionDetails>;
  openSettings(): Promise<void>;
}

export default TurboModuleRegistry.get<Spec>('HealthConnectExercise');

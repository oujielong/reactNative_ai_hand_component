import { useEffect, useState } from 'react';
import { Button, ScrollView, StyleSheet, Text, View } from 'react-native';
import {
  getGrantedPermissions,
  getSdkStatus,
  getSessionDetails,
  listSessions,
  openSettings,
  requestPermissions,
  type ExerciseSession,
  type ExerciseSessionDetails,
  type HealthPermission,
  type ListSessionsOptions,
  type SdkStatus,
} from 'react-native-health-connect-exercise';

const ALL_PERMISSIONS: ReadonlyArray<HealthPermission> = [
  'exercise',
  'steps',
  'distance',
  'totalCalories',
  'heartRate',
];

const endTime = new Date();
const startTime = new Date(endTime.getTime() - 7 * 24 * 60 * 60 * 1000);
const SESSION_QUERY: ListSessionsOptions = {
  startTime: startTime.toISOString(),
  endTime: endTime.toISOString(),
  pageSize: 5,
  ascending: false,
};

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : String(error);
}

export default function App() {
  const [sdkStatus, setSdkStatus] = useState<SdkStatus | null>(null);
  const [granted, setGranted] = useState<HealthPermission[]>([]);
  const [sessions, setSessions] = useState<ExerciseSession[]>([]);
  const [nextPageToken, setNextPageToken] = useState<string | null>(null);
  const [details, setDetails] = useState<ExerciseSessionDetails | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getSdkStatus()
      .then(setSdkStatus)
      .catch((reason: unknown) => setError(errorMessage(reason)));
  }, []);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(null);
    try {
      await action();
    } catch (reason: unknown) {
      setError(errorMessage(reason));
    } finally {
      setBusy(false);
    }
  }

  function refreshPermissions() {
    return run(async () => {
      setGranted(await getGrantedPermissions());
    });
  }

  function requestAllPermissions() {
    return run(async () => {
      setGranted(await requestPermissions(ALL_PERMISSIONS));
    });
  }

  function loadSessions(append: boolean) {
    return run(async () => {
      const page = await listSessions({
        ...SESSION_QUERY,
        pageToken: append ? nextPageToken : null,
      });
      setSessions((current) =>
        append ? [...current, ...page.sessions] : [...page.sessions]
      );
      setNextPageToken(page.nextPageToken);
      if (!append) setDetails(null);
    });
  }

  function loadDetails(session: ExerciseSession) {
    return run(async () => {
      setDetails(await getSessionDetails(session.metadata.id));
    });
  }

  return (
    <ScrollView contentContainerStyle={styles.container}>
      <Text style={styles.title}>Health Connect 运动数据</Text>
      <Text style={styles.caption}>
        React Native 0.76.9 · TurboModule · 新架构已开启
      </Text>

      <View style={styles.card}>
        <Text style={styles.heading}>SDK 状态：{sdkStatus ?? '读取中'}</Text>
        <Text>updateRequired 表示未安装或需要更新 Health Connect。</Text>
        <View style={styles.button}>
          <Button
            title="打开 Health Connect 设置"
            onPress={() => run(openSettings)}
            disabled={busy}
          />
        </View>
      </View>

      <View style={styles.card}>
        <Text style={styles.heading}>读取权限</Text>
        <Text>
          已授权：{granted.length > 0 ? granted.join('、') : '尚未查询或无'}
        </Text>
        <View style={styles.button}>
          <Button
            title="申请全部读取权限"
            disabled={busy}
            onPress={requestAllPermissions}
          />
        </View>
        <Button
          title="刷新权限状态"
          disabled={busy}
          onPress={refreshPermissions}
        />
      </View>

      <View style={styles.card}>
        <Text style={styles.heading}>最近 7 天的运动记录</Text>
        <View style={styles.button}>
          <Button
            title="查询运动记录"
            disabled={busy}
            onPress={() => loadSessions(false)}
          />
        </View>
        <Button
          title="加载下一页"
          disabled={busy || nextPageToken == null}
          onPress={() => loadSessions(true)}
        />
        {sessions.length === 0 ? (
          <Text style={styles.muted}>暂无已查询记录</Text>
        ) : null}
        {sessions.map((session) => (
          <View key={session.metadata.id} style={styles.session}>
            <Text style={styles.sessionTitle}>
              {session.title ?? session.exerciseTypeName}
            </Text>
            <Text>类型值：{session.exerciseType}</Text>
            <Text>开始：{session.startTime}</Text>
            <Text>来源：{session.metadata.dataOrigin}</Text>
            <Button
              title="读取运动详情"
              disabled={busy}
              onPress={() => loadDetails(session)}
            />
          </View>
        ))}
      </View>

      {details ? (
        <View style={styles.card}>
          <Text style={styles.heading}>运动详情</Text>
          <Text>步数记录：{details.steps.length} 条</Text>
          <Text>距离记录：{details.distance.length} 条</Text>
          <Text>总卡路里记录：{details.totalCaloriesBurned.length} 条</Text>
          <Text>
            心率记录：{details.heartRate.length} 条（
            {details.heartRate.reduce(
              (sum, record) => sum + record.samples.length,
              0
            )}{' '}
            个采样点）
          </Text>
        </View>
      ) : null}

      {busy ? <Text style={styles.status}>正在处理…</Text> : null}
      {error ? <Text style={styles.error}>错误：{error}</Text> : null}

      <View style={styles.card}>
        <Text style={styles.heading}>权限用途说明</Text>
        <Text style={styles.privacy}>
          本示例只在本机读取并展示 Health Connect
          运动数据，不保存、不上传，也不写入或修改健康数据。
        </Text>
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    padding: 20,
    paddingTop: 56,
    paddingBottom: 40,
    backgroundColor: '#f5f7fb',
    gap: 14,
  },
  title: {
    fontSize: 26,
    fontWeight: '700',
    color: '#14213d',
  },
  caption: {
    color: '#526079',
  },
  card: {
    padding: 16,
    borderRadius: 12,
    backgroundColor: '#ffffff',
    gap: 10,
  },
  heading: {
    fontSize: 17,
    fontWeight: '600',
    color: '#14213d',
  },
  button: {
    marginBottom: 4,
  },
  session: {
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: '#aab2c0',
    paddingTop: 12,
    marginTop: 4,
    gap: 6,
  },
  sessionTitle: {
    fontSize: 16,
    fontWeight: '600',
  },
  muted: {
    color: '#687386',
  },
  status: {
    textAlign: 'center',
  },
  error: {
    color: '#b42318',
  },
  privacy: {
    lineHeight: 21,
  },
});

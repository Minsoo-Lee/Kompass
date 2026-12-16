import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, Pressable, StyleSheet, TextInput, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { createPlan, getCurrentPlan, resubmitPlan } from '@/api/plans';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import type { FieldError } from '@/types/error';
import type { Rejection } from '@/types/plan';

// API 명세 5장: 목표 1~100자, 할 일 1~3개 각 1~30자, 기간 4, 12, 20주
const GOAL_MAX = 100;
const TASK_MAX = 30;
const TASK_COUNT_MAX = 3;
const DURATIONS = [4, 12, 20] as const;

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/**
 * 계획 작성 (F7)과 반려된 계획 고치기 (F10). 경로에 planId가 있으면 고치기다.
 * 셋 다 채워야 제출 버튼이 눌린다.
 */
export default function PlanEditScreen() {
  const { planId: planIdParam } = useLocalSearchParams<{ planId?: string }>();
  const planId = planIdParam === undefined ? null : Number(planIdParam);
  const isEdit = planId !== null;

  const [goal, setGoal] = useState('');
  const [tasks, setTasks] = useState<string[]>(['']);
  const [durationWeeks, setDurationWeeks] = useState<number | null>(null);
  const [rejections, setRejections] = useState<Rejection[]>([]);
  // 고치기는 기존 값을 다 읽은 뒤에 보여 준다
  const [loaded, setLoaded] = useState(!isEdit);
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldError[]>([]);

  const load = useCallback(async () => {
    try {
      const { plan } = await getCurrentPlan();
      if (plan === null || plan.id !== planId || plan.phase !== 'REJECTED') {
        // 이미 다시 냈거나 단계가 바뀌었다. 홈이 지금 상태의 카드를 보여 준다
        router.back();
        return;
      }
      setGoal(plan.goal);
      setTasks(plan.tasks.map((t) => t.title));
      setDurationWeeks(plan.durationWeeks);
      setRejections(plan.rejections);
      setLoaded(true);
    } catch (e) {
      setError(messageOf(e));
    }
  }, [planId]);

  useEffect(() => {
    if (isEdit) {
      void load();
    }
  }, [isEdit, load]);

  const reasonOf = (field: string) => fieldErrors.find((f) => f.field === field)?.reason ?? null;

  const filled = goal.trim() !== '' && tasks.every((t) => t.trim() !== '') && durationWeeks !== null;

  const submit = async () => {
    if (busyRef.current || !filled || durationWeeks === null) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    setFieldErrors([]);
    const body = { goal: goal.trim(), durationWeeks, tasks: tasks.map((t) => t.trim()) };
    try {
      await (planId === null ? createPlan(body) : resubmitPlan(planId, body));
      // 홈으로 돌아가면 홈이 새로 읽어 승인 대기 카드를 보여 준다
      router.back();
      return;
    } catch (e) {
      if (
        e instanceof ApiError &&
        (e.code === 'PLAN_ALREADY_EXISTS' || e.code === 'PLAN_NOT_REJECTED' || e.code === 'NOT_FOUND')
      ) {
        Alert.alert(e.message, undefined, [{ text: '확인', onPress: () => router.back() }]);
      } else {
        if (e instanceof ApiError) {
          setFieldErrors(e.fieldErrors);
        }
        setError(messageOf(e));
      }
    }
    busyRef.current = false;
    setBusy(false);
  };

  const setTask = (index: number, text: string) => setTasks((list) => list.map((t, i) => (i === index ? text : t)));
  const removeTask = (index: number) => setTasks((list) => list.filter((_, i) => i !== index));
  const addTask = () => setTasks((list) => [...list, '']);

  const retry = () => {
    setError(null);
    void load();
  };

  if (!loaded) {
    return (
      <Screen header>
        <View style={styles.body}>
          {error === null ? (
            <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
          ) : (
            <>
              <AppText accessibilityLiveRegion="polite" style={styles.error}>
                {error}
              </AppText>
              <AppButton label="다시 시도" onPress={retry} />
            </>
          )}
        </View>
      </Screen>
    );
  }

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          {isEdit ? '계획 고치기' : '계획 쓰기'}
        </AppText>

        {rejections.length > 0 && (
          <View style={styles.reasons}>
            <AppText style={styles.label}>코치의 말</AppText>
            {rejections.map((r) => (
              <AppText key={r.createdAt}>{r.reason}</AppText>
            ))}
          </View>
        )}

        <View style={styles.field}>
          <AppText style={styles.label}>목표 한 문장</AppText>
          <TextInput
            value={goal}
            onChangeText={setGoal}
            maxLength={GOAL_MAX}
            accessibilityLabel="목표 한 문장"
            editable={!busy}
            style={styles.input}
          />
          <AppText style={styles.hint}>
            {goal.length}/{GOAL_MAX}자
          </AppText>
          <Reason text={reasonOf('goal')} />
        </View>

        <View style={styles.field}>
          <AppText style={styles.label}>매일 할 일 (최대 {TASK_COUNT_MAX}개)</AppText>
          {tasks.map((task, index) => (
            // 칸을 지우면 뒤 칸이 앞으로 당겨진다. 칸에 따로 붙일 이름이 없어 순서를 쓴다
            <View key={index} style={styles.field}>
              <View style={styles.taskRow}>
                <TextInput
                  value={task}
                  onChangeText={(text) => setTask(index, text)}
                  maxLength={TASK_MAX}
                  accessibilityLabel={`할 일 ${index + 1}`}
                  editable={!busy}
                  style={[styles.input, styles.taskInput]}
                />
                {tasks.length > 1 && (
                  <Pressable
                    accessibilityRole="button"
                    accessibilityLabel={`할 일 ${index + 1} 지우기`}
                    disabled={busy}
                    onPress={() => removeTask(index)}
                    style={styles.remove}
                  >
                    <AppText style={styles.removeLabel}>지우기</AppText>
                  </Pressable>
                )}
              </View>
              <Reason text={reasonOf(`tasks[${index}]`)} />
            </View>
          ))}
          {tasks.length < TASK_COUNT_MAX && <AppButton label="할 일 더하기" disabled={busy} onPress={addTask} />}
          <Reason text={reasonOf('tasks')} />
        </View>

        <View style={styles.field}>
          <AppText style={styles.label}>기간</AppText>
          <View style={styles.durations}>
            {DURATIONS.map((weeks) => {
              const selected = durationWeeks === weeks;
              return (
                <Pressable
                  key={weeks}
                  accessibilityRole="radio"
                  accessibilityState={{ selected, disabled: busy }}
                  disabled={busy}
                  onPress={() => setDurationWeeks(weeks)}
                  style={[styles.duration, selected && styles.durationSelected]}
                >
                  <AppText style={[styles.durationLabel, selected && styles.durationLabelSelected]}>{weeks}주</AppText>
                </Pressable>
              );
            })}
          </View>
          <Reason text={reasonOf('durationWeeks')} />
        </View>

        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        <AppButton label={isEdit ? '다시 제출하기' : '제출하기'} disabled={busy || !filled} onPress={() => void submit()} />
      </View>
    </Screen>
  );
}

function Reason({ text }: { text: string | null }) {
  return text === null ? null : (
    <AppText accessibilityLiveRegion="polite" style={styles.error}>
      {text}
    </AppText>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  field: { gap: 8 },
  label: { fontWeight: '700' },
  hint: { fontSize: 14, alignSelf: 'flex-end' },
  error: { color: colors.orange },
  reasons: { borderLeftWidth: 3, borderLeftColor: colors.orange, paddingLeft: 12, gap: 8 },
  input: {
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontSize: 16,
    fontFamily: fonts.regular,
    color: colors.navy,
  },
  taskRow: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  taskInput: { flex: 1 },
  remove: { paddingVertical: 12, paddingHorizontal: 8 },
  removeLabel: { color: colors.orange },
  durations: { flexDirection: 'row', gap: 8 },
  duration: {
    flex: 1,
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingVertical: 12,
    alignItems: 'center',
  },
  durationSelected: { backgroundColor: colors.navy },
  durationLabel: { textAlign: 'center' },
  durationLabelSelected: { color: colors.background, fontWeight: '700' },
});

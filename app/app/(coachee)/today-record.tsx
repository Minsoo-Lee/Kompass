import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, TextInput, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCurrentPlan } from '@/api/plans';
import { getRecords, saveRecord } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { addDays, koreaToday } from '@/koreaDate';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import type { FieldError } from '@/types/error';
import type { Plan } from '@/types/plan';

const COMMENT_MAX = 300;
const SCORES = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10];

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** "2026-11-26"을 "11월 26일"로. 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
function formatDate(date: string): string {
  const m = /^\d{4}-(\d{2})-(\d{2})/.exec(date);
  return m ? `${Number(m[1])}월 ${Number(m[2])}일` : '';
}

/** 그날 기록할 수 있는지. 서버가 최종 판단하고, 여기서는 안내를 먼저 보여 주려고 본다 (API 명세 7장, F15). */
function canRecord(plan: Plan | null, date: string): plan is Plan {
  return (
    plan !== null &&
    (plan.phase === 'IN_PROGRESS' || plan.phase === 'REVIEW_PENDING') &&
    plan.startDate !== null &&
    plan.endDate !== null &&
    plan.startDate <= date &&
    date <= plan.endDate
  );
}

/**
 * 오늘 기록 (F13, F14, F15). 경로의 day가 yesterday면 어제 기록이다.
 * 할 일마다 점수가 있고 하루 한마디가 있어야 저장 버튼이 눌린다.
 */
export default function TodayRecordScreen() {
  const { day } = useLocalSearchParams<{ day?: string }>();
  const isYesterday = day === 'yesterday';
  // 화면을 연 순간의 날짜로 고정한다. 자정을 넘겨도 처음 고른 날에 저장한다
  const [date] = useState(() => (isYesterday ? addDays(koreaToday(), -1) : koreaToday()));

  const [plan, setPlan] = useState<Plan | null>(null);
  // null: 아직 읽는 중, false: 기록할 수 없음
  const [recordable, setRecordable] = useState<boolean | null>(null);
  const [scores, setScores] = useState<Record<number, number>>({});
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldError[]>([]);

  const load = useCallback(async () => {
    try {
      const { plan: current } = await getCurrentPlan();
      if (!canRecord(current, date)) {
        setRecordable(false);
        return;
      }
      const record = (await getRecords(current.id)).find((r) => r.date === date);
      if (record !== undefined) {
        setScores(Object.fromEntries(record.scores.map((s) => [s.taskId, s.score])));
        setComment(record.comment);
      }
      setPlan(current);
      setRecordable(true);
    } catch (e) {
      setError(messageOf(e));
    }
  }, [date]);

  useEffect(() => {
    void load();
  }, [load]);

  const title = isYesterday ? '어제 기록' : '오늘 기록';
  const filled = plan !== null && plan.tasks.every((t) => scores[t.id] !== undefined) && comment.trim() !== '';

  const save = async () => {
    if (busyRef.current || plan === null) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    setFieldErrors([]);
    try {
      await saveRecord(plan.id, date, {
        scores: plan.tasks.map((t) => ({ taskId: t.id, score: scores[t.id] })),
        comment: comment.trim(),
      });
      // 홈으로 돌아가면 홈이 새로 읽어 기록을 마친 카드를 보여 준다
      router.back();
      return;
    } catch (e) {
      setError(messageOf(e));
      setFieldErrors(e instanceof ApiError ? e.fieldErrors : []);
    }
    busyRef.current = false;
    setBusy(false);
  };

  const retry = () => {
    setError(null);
    void load();
  };

  if (recordable === false) {
    return (
      <Screen header>
        <View style={styles.body}>
          <AppText variant="title" accessibilityRole="header">
            {title}
          </AppText>
          <AppText>지금은 이날 기록을 남길 수 없어요.</AppText>
          <AppButton label="돌아가기" onPress={() => router.back()} />
        </View>
      </Screen>
    );
  }

  if (plan === null) {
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
        <View>
          <AppText variant="title" accessibilityRole="header">
            {title}
          </AppText>
          <AppText>{formatDate(date)}</AppText>
        </View>

        <View style={styles.goal}>
          <AppText style={styles.label}>목표</AppText>
          <AppText>{plan.goal}</AppText>
        </View>

        {plan.tasks.map((task) => {
          const picked = scores[task.id];
          return (
            <View key={task.id} style={styles.field}>
              <AppText style={styles.label}>{task.title}</AppText>
              <View style={styles.scores} accessibilityRole="radiogroup">
                {SCORES.map((n) => {
                  const selected = picked === n;
                  return (
                    <Pressable
                      key={n}
                      accessibilityRole="radio"
                      accessibilityLabel={`${task.title} ${n}점`}
                      accessibilityState={{ selected, disabled: busy }}
                      disabled={busy}
                      onPress={() => setScores((prev) => ({ ...prev, [task.id]: n }))}
                      style={[styles.score, selected && styles.scoreSelected]}
                    >
                      <AppText style={[styles.scoreLabel, selected && styles.scoreLabelSelected]}>{n}</AppText>
                    </Pressable>
                  );
                })}
              </View>
              <AppText style={styles.hint}>{picked === undefined ? '점수를 골라 주세요' : `${picked}점`}</AppText>
            </View>
          );
        })}

        <View style={styles.field}>
          <AppText style={styles.label}>하루 한마디</AppText>
          <TextInput
            value={comment}
            onChangeText={setComment}
            maxLength={COMMENT_MAX}
            multiline
            accessibilityLabel="하루 한마디"
            editable={!busy}
            style={[styles.input, styles.comment]}
          />
          <AppText style={styles.hint}>
            {comment.length}/{COMMENT_MAX}자
          </AppText>
        </View>

        {error !== null && (
          <View accessibilityLiveRegion="polite" style={styles.errors}>
            <AppText style={styles.error}>{error}</AppText>
            {fieldErrors.map((f) => (
              <AppText key={f.field} style={styles.error}>
                {f.reason}
              </AppText>
            ))}
          </View>
        )}
        <AppButton label="저장" disabled={busy || !filled} onPress={() => void save()} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  field: { gap: 8 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  label: { fontWeight: '700' },
  hint: { fontSize: 14, alignSelf: 'flex-end' },
  errors: { gap: 4 },
  error: { color: colors.orange },
  scores: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  // 한 줄에 6개쯤 들어가고, 글자가 커지면 줄이 늘어난다
  score: {
    flexBasis: '13%',
    flexGrow: 1,
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingVertical: 12,
    alignItems: 'center',
  },
  scoreSelected: { backgroundColor: colors.navy },
  scoreLabel: { textAlign: 'center' },
  scoreLabelSelected: { color: colors.background, fontWeight: '700' },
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
  comment: { minHeight: 120, textAlignVertical: 'top' },
});

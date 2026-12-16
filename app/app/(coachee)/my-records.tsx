import { router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCurrentPlan } from '@/api/plans';
import { getRecords } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { addDays, koreaToday } from '@/koreaDate';
import { colors } from '@/theme/colors';
import type { Plan } from '@/types/plan';
import type { DailyRecord } from '@/types/record';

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

/** 내 기록을 볼 수 있는 단계. 시작했고 아직 끝나지 않은 계획이다 (F16). */
function canView(plan: Plan | null): plan is Plan & { startDate: string; endDate: string } {
  return (
    (plan?.phase === 'IN_PROGRESS' || plan?.phase === 'REVIEW_PENDING' || plan?.phase === 'CHEER_PENDING') &&
    plan.startDate !== null &&
    plan.endDate !== null
  );
}

/** 시작일부터 오늘까지, 종료일을 넘지 않는 날짜들. 오름차순. "YYYY-MM-DD"는 글자 비교가 날짜 비교와 같다. */
function recordDates(startDate: string, endDate: string, today: string): string[] {
  const last = today < endDate ? today : endDate;
  const dates: string[] = [];
  for (let d = startDate; d <= last; d = addDays(d, 1)) {
    dates.push(d);
  }
  return dates;
}

/** 내 기록 (F16). 지금 계획의 날마다 점수와 하루 한마디를 보기만 한다. 기록이 없는 날은 "기록 없음"이다 (PRD 4장 빈 날). */
export default function MyRecordsScreen() {
  const [plan, setPlan] = useState<(Plan & { startDate: string; endDate: string }) | null>(null);
  const [records, setRecords] = useState<Map<string, DailyRecord>>(new Map());
  // null: 아직 읽는 중, false: 볼 기록이 없는 단계
  const [viewable, setViewable] = useState<boolean | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const { plan: current } = await getCurrentPlan();
      if (!canView(current)) {
        setViewable(false);
        return;
      }
      const list = await getRecords(current.id);
      setRecords(new Map(list.map((r) => [r.date, r])));
      setPlan(current);
      setViewable(true);
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const retry = () => {
    setError(null);
    void load();
  };

  if (viewable === false) {
    return (
      <Screen header>
        <View style={styles.body}>
          <AppText variant="title" accessibilityRole="header">
            내 기록
          </AppText>
          <AppText>지금은 볼 기록이 없어요.</AppText>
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

  const dates = recordDates(plan.startDate, plan.endDate, koreaToday());

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          내 기록
        </AppText>

        <View style={styles.goal}>
          <AppText style={styles.label}>목표</AppText>
          <AppText>{plan.goal}</AppText>
        </View>

        {dates.map((date, i) => {
          const record = records.get(date);
          return (
            <View key={date} style={styles.day}>
              <AppText
                style={styles.label}
                accessibilityRole="header"
                accessibilityLabel={`${formatDate(date)} ${i + 1}일째`}
              >
                {formatDate(date)} · {i + 1}일째
              </AppText>
              {record === undefined ? (
                <AppText style={styles.empty}>기록 없음</AppText>
              ) : (
                <>
                  {plan.tasks.map((task) => {
                    const score = record.scores.find((s) => s.taskId === task.id);
                    return (
                      <View
                        key={task.id}
                        style={styles.row}
                        accessible
                        accessibilityLabel={
                          score === undefined ? `${task.title} 기록 없음` : `${task.title} ${score.score}점`
                        }
                      >
                        <AppText style={styles.task}>{task.title}</AppText>
                        <AppText style={styles.score}>{score === undefined ? '기록 없음' : `${score.score}점`}</AppText>
                      </View>
                    );
                  })}
                  <AppText>{record.comment}</AppText>
                </>
              )}
            </View>
          );
        })}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  label: { fontWeight: '700' },
  error: { color: colors.orange },
  day: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 8 },
  // 큰 글자에서 할 일 이름이 길면 줄을 바꾸고, 점수는 오른쪽에 붙는다
  row: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', gap: 8 },
  task: { flexShrink: 1 },
  score: { fontWeight: '700' },
  empty: { color: colors.darkGreen },
});

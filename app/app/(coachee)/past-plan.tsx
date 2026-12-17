import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { messageOf } from '@/api/client';
import { getPlan } from '@/api/plans';
import { getRecords } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { DayRecords } from '@/components/DayRecords';
import { Screen } from '@/components/Screen';
import { formatDate, koreaDateOf } from '@/koreaDate';
import { colors } from '@/theme/colors';
import type { Plan } from '@/types/plan';
import type { DailyRecord } from '@/types/record';

/** 날짜별 기록의 마지막 날. 끝난 계획은 종료일, 중단한 계획은 중단한 날(한국 날짜)이다. */
function lastRecordDate(plan: Plan): string | null {
  return plan.phase === 'STOPPED' && plan.stoppedAt !== null ? koreaDateOf(plan.stoppedAt) : plan.endDate;
}

/** 지난 계획 상세 (F16, F19). 목표, 할 일, 복기, 응원글, 날짜별 기록을 보기만 한다. 답글은 없다. */
export default function PastPlanScreen() {
  const { planId } = useLocalSearchParams<{ planId?: string }>();
  const [plan, setPlan] = useState<Plan | null>(null);
  const [records, setRecords] = useState<DailyRecord[]>([]);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const data = await getPlan(Number(planId));
      setRecords(data.startDate !== null ? await getRecords(data.id) : []);
      setPlan(data);
    } catch (e) {
      setError(messageOf(e));
    }
  }, [planId]);

  useEffect(() => {
    void load();
  }, [load]);

  const retry = () => {
    setError(null);
    void load();
  };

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
              <AppButton label="돌아가기" onPress={() => router.back()} />
            </>
          )}
        </View>
      </Screen>
    );
  }

  const lastDate = lastRecordDate(plan);

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          지난 계획
        </AppText>

        <View style={styles.goal}>
          <AppText style={styles.label}>목표</AppText>
          <AppText>{plan.goal}</AppText>
        </View>
        <AppText>단계: {plan.phase === 'STOPPED' ? '중단됨' : '완료'}</AppText>
        <AppText>
          기간: {plan.durationWeeks}주
          {plan.startDate !== null && plan.endDate !== null
            ? ` (${formatDate(plan.startDate)} ~ ${formatDate(plan.endDate)})`
            : ''}
        </AppText>
        <AppText>기록한 날 {plan.recordedDays}일</AppText>
        <View style={styles.section}>
          <AppText style={styles.label}>매일 할 일</AppText>
          {plan.tasks.map((task) => (
            <AppText key={task.id}>{task.title}</AppText>
          ))}
        </View>

        {plan.phase === 'STOPPED' && <AppText>중단한 계획이라 복기와 응원글이 없어요.</AppText>}
        {plan.review !== null && (
          <View style={styles.section}>
            <AppText style={styles.label} accessibilityRole="header">
              내 복기
            </AppText>
            <AppText>{plan.review.content}</AppText>
          </View>
        )}
        {plan.cheer !== null && (
          <View style={styles.cheer}>
            <AppText style={styles.label} accessibilityRole="header">
              코치의 응원글
            </AppText>
            <AppText>{plan.cheer.content}</AppText>
          </View>
        )}

        {plan.startDate !== null && lastDate !== null && (
          <>
            <AppText style={styles.label} accessibilityRole="header">
              날짜별 기록
            </AppText>
            <DayRecords startDate={plan.startDate} endDate={lastDate} tasks={plan.tasks} records={records} />
          </>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  cheer: { borderLeftWidth: 3, borderLeftColor: colors.orange, paddingLeft: 12, gap: 4 },
  section: { gap: 4 },
  label: { fontWeight: '700' },
  error: { color: colors.orange },
});

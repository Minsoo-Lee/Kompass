import { router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCurrentPlan } from '@/api/plans';
import { getRecords } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { DayRecords } from '@/components/DayRecords';
import { Screen } from '@/components/Screen';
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

/** 내 기록을 볼 수 있는 단계. 시작했고 아직 끝나지 않은 계획이다 (F16). */
function canView(plan: Plan | null): plan is Plan & { startDate: string; endDate: string } {
  return (
    (plan?.phase === 'IN_PROGRESS' || plan?.phase === 'REVIEW_PENDING' || plan?.phase === 'CHEER_PENDING') &&
    plan.startDate !== null &&
    plan.endDate !== null
  );
}

/** 내 기록 (F16). 지금 계획의 날마다 점수와 하루 한마디를 보기만 한다. 기록이 없는 날은 "기록 없음"이다 (PRD 4장 빈 날). */
export default function MyRecordsScreen() {
  const [plan, setPlan] = useState<(Plan & { startDate: string; endDate: string }) | null>(null);
  const [records, setRecords] = useState<DailyRecord[]>([]);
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
      setRecords(list);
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

        <DayRecords startDate={plan.startDate} endDate={plan.endDate} tasks={plan.tasks} records={records} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  label: { fontWeight: '700' },
  error: { color: colors.orange },
});

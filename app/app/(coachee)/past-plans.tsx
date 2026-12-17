import { router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { messageOf } from '@/api/client';
import { getPastPlans } from '@/api/plans';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { formatDate } from '@/koreaDate';
import { colors } from '@/theme/colors';
import type { PlanSummary } from '@/types/plan';

/** API 명세 0장 "계획 단계"의 PRD 단계 이름. */
const PHASE_LABELS: Record<PlanSummary['phase'], string> = {
  COMPLETED: '완료',
  STOPPED: '중단됨',
};

/** 지난 계획 (F16). 끝났거나 중단한 내 계획을 최근 순으로 보여 주고, 누르면 상세로 간다. */
export default function PastPlansScreen() {
  const [plans, setPlans] = useState<PlanSummary[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      setPlans(await getPastPlans());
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

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          지난 계획
        </AppText>
        {plans === null ? (
          error === null ? (
            <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
          ) : (
            <>
              <AppText accessibilityLiveRegion="polite" style={styles.error}>
                {error}
              </AppText>
              <AppButton label="다시 시도" onPress={retry} />
            </>
          )
        ) : plans.length === 0 ? (
          <AppText>아직 지난 계획이 없어요.</AppText>
        ) : (
          plans.map((plan) => (
            <View key={plan.id} style={styles.card}>
              <AppText style={styles.label}>{PHASE_LABELS[plan.phase]}</AppText>
              <AppText>{plan.goal}</AppText>
              <AppText>
                {plan.durationWeeks}주 ({formatDate(plan.startDate)} ~ {formatDate(plan.endDate)})
              </AppText>
              <AppText>기록한 날 {plan.recordedDays}일</AppText>
              <AppButton
                label="자세히 보기"
                onPress={() => router.push({ pathname: '/past-plan', params: { planId: String(plan.id) } })}
              />
            </View>
          ))
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  card: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 8 },
  label: { fontWeight: '700', color: colors.darkGreen },
  error: { color: colors.orange },
});

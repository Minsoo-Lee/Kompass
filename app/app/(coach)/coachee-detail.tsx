import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCoachee } from '@/api/coachees';
import { getRecords } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { DayRecords, formatDate } from '@/components/DayRecords';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import type { CoacheeDetail } from '@/types/coachee';
import type { Phase, Plan } from '@/types/plan';
import type { DailyRecord } from '@/types/record';

/** API 명세 0장 "계획 단계"의 PRD 단계 이름. */
const PHASE_LABELS: Record<Phase, string> = {
  PENDING: '승인 대기',
  REJECTED: '반려됨',
  APPROVED: '승인됨 (내일 시작)',
  IN_PROGRESS: '진행 중',
  REVIEW_PENDING: '복기 대기',
  CHEER_PENDING: '응원 대기',
  COMPLETED: '완료',
  STOPPED: '중단됨',
};

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** 날짜별 기록을 보여 줄 단계. 내 기록 화면과 같다: 시작했고 아직 끝나지 않은 계획이다. */
function hasRecords(plan: Plan | null): plan is Plan & { startDate: string; endDate: string } {
  return (
    (plan?.phase === 'IN_PROGRESS' || plan?.phase === 'REVIEW_PENDING' || plan?.phase === 'CHEER_PENDING') &&
    plan.startDate !== null &&
    plan.endDate !== null
  );
}

/** 피코칭자 상세 (F21). 지금 계획과 날마다 점수, 하루 한마디를 보기만 한다. */
export default function CoacheeDetailScreen() {
  const { userId } = useLocalSearchParams<{ userId?: string }>();
  const [detail, setDetail] = useState<CoacheeDetail | null>(null);
  const [records, setRecords] = useState<DailyRecord[]>([]);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const data = await getCoachee(Number(userId));
      setRecords(hasRecords(data.currentPlan) ? await getRecords(data.currentPlan.id) : []);
      setDetail(data);
    } catch (e) {
      // 한 번 읽은 뒤 실패해도 옛 내용 대신 오류 화면을 보인다
      setDetail(null);
      setError(messageOf(e));
    }
  }, [userId]);

  // 계획 승인 화면에서 승인, 반려하고 돌아오면 바뀐 단계를 다시 읽는다
  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const retry = () => {
    void load();
  };

  if (detail === null) {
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

  const plan = detail.currentPlan;

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          {detail.user.realName ?? ''}
        </AppText>

        {plan === null ? (
          <AppText>지금 진행하는 계획이 없어요.</AppText>
        ) : (
          <>
            <View style={styles.goal}>
              <AppText style={styles.label}>목표</AppText>
              <AppText>{plan.goal}</AppText>
            </View>
            <AppText>단계: {PHASE_LABELS[plan.phase]}</AppText>
            <AppText>
              기간: {plan.durationWeeks}주
              {plan.startDate !== null && plan.endDate !== null
                ? ` (${formatDate(plan.startDate)} ~ ${formatDate(plan.endDate)})`
                : ''}
            </AppText>
            {plan.phase === 'IN_PROGRESS' && plan.dayNumber !== null && (
              <AppText>
                {plan.totalDays}일 중 {plan.dayNumber}일째
              </AppText>
            )}
            <View style={styles.tasks}>
              <AppText style={styles.label}>매일 할 일</AppText>
              {plan.tasks.map((task) => (
                <AppText key={task.id}>{task.title}</AppText>
              ))}
            </View>
            {hasRecords(plan) && (
              <DayRecords startDate={plan.startDate} endDate={plan.endDate} tasks={plan.tasks} records={records} />
            )}
            {plan.phase === 'PENDING' && (
              <AppButton label="계획 승인하러 가기" onPress={() => router.push('/plan-approval')} />
            )}
          </>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  tasks: { gap: 4 },
  label: { fontWeight: '700' },
  error: { color: colors.orange },
});

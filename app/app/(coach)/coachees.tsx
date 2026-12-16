import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCoachees } from '@/api/coachees';
import { getPendingPlans } from '@/api/plans';
import { getSignups } from '@/api/signups';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import type { Badge, CoacheeListItem } from '@/types/coachee';

/** API 명세 9장의 화면 뱃지. */
const BADGE_LABELS: Record<Badge, string> = {
  SIGNUP_PENDING: '가입 대기',
  PLAN_PENDING: '계획 승인 대기',
  CHEER_PENDING: '응원 대기',
  IN_PROGRESS: '진행 중',
  NO_PLAN: '계획 작성 전',
};

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** 피코칭자 한 사람. 누르면 상세로 간다 (F20). */
function CoacheeRow({ item }: { item: CoacheeListItem }) {
  const plan = item.currentPlan;
  const progress =
    plan?.phase === 'IN_PROGRESS' && plan.dayNumber !== null ? `${plan.totalDays}일 중 ${plan.dayNumber}일째` : null;
  const badge = BADGE_LABELS[item.badge];
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={[item.realName, badge, plan?.goal, progress].filter(Boolean).join(', ')}
      onPress={() => router.push({ pathname: '/coachee-detail', params: { userId: String(item.userId) } })}
      style={({ pressed }) => [styles.row, pressed && styles.pressed]}
    >
      <View style={styles.rowTop}>
        <AppText style={styles.name}>{item.realName}</AppText>
        <AppText style={styles.badge}>{badge}</AppText>
      </View>
      {plan !== null && <AppText>{plan.goal}</AppText>}
      {progress !== null && <AppText>{progress}</AppText>}
    </Pressable>
  );
}

export default function CoacheesScreen() {
  const [pendingCount, setPendingCount] = useState<number | null>(null);
  const [pendingPlanCount, setPendingPlanCount] = useState<number | null>(null);
  const [coachees, setCoachees] = useState<CoacheeListItem[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  // 가입 승인, 계획 승인 화면에서 돌아올 때마다 대기 수를 다시 읽는다
  useFocusEffect(
    useCallback(() => {
      let active = true;
      getSignups()
        .then((list) => active && setPendingCount(list.length))
        .catch(() => {
          // 읽지 못하면 수 없이 보여 준다. 401이면 API 클라이언트가 로그인 화면으로 보냈다
        });
      getPendingPlans()
        .then((list) => active && setPendingPlanCount(list.length))
        .catch(() => {
          // 읽지 못하면 수 없이 보여 준다. 401이면 API 클라이언트가 로그인 화면으로 보냈다
        });
      getCoachees()
        .then((list) => {
          if (active) {
            setCoachees(list);
            setError(null);
          }
        })
        .catch((e: unknown) => active && setError(messageOf(e)));
      return () => {
        active = false;
      };
    }, []),
  );

  return (
    <Screen>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          피코칭자 목록
        </AppText>
        <AppButton
          label={pendingCount === null ? '가입 대기' : `가입 대기 ${pendingCount}명`}
          onPress={() => router.push('/signup-approval')}
        />
        <AppButton
          label={pendingPlanCount === null ? '계획 승인 대기' : `계획 승인 대기 ${pendingPlanCount}명`}
          onPress={() => router.push('/plan-approval')}
        />
        <AppButton label="설정" onPress={() => router.push('/settings')} />

        {error !== null ? (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        ) : coachees === null ? (
          <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
        ) : coachees.length === 0 ? (
          <AppText>아직 피코칭자가 없어요.</AppText>
        ) : (
          // 순서는 서버가 정한다. 코치가 할 일이 있는 사람이 위에 온다 (API 명세 9장)
          coachees.map((item) => <CoacheeRow key={item.userId} item={item} />)
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  row: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 6 },
  pressed: { opacity: 0.6 },
  // 큰 글자에서 이름이 길면 뱃지가 아랫줄로 내려간다
  rowTop: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', gap: 8 },
  name: { fontWeight: '700', flexShrink: 1 },
  badge: { fontWeight: '700', color: colors.darkGreen },
  error: { color: colors.orange },
});

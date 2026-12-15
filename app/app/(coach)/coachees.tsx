import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { getPendingPlans } from '@/api/plans';
import { getSignups } from '@/api/signups';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';

export default function CoacheesScreen() {
  const [pendingCount, setPendingCount] = useState<number | null>(null);
  const [pendingPlanCount, setPendingPlanCount] = useState<number | null>(null);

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
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
});

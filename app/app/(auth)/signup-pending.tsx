import { router } from 'expo-router';
import { useEffect } from 'react';
import { AppState, StyleSheet, View } from 'react-native';

import { getMe } from '@/api/users';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { screenFor } from '@/routes';

/** 코치의 가입 승인을 기다리는 화면 (F3). 앱이 다시 앞으로 올 때마다 승인되었는지 본다. */
export default function SignupPendingScreen() {
  useEffect(() => {
    const check = async () => {
      try {
        const next = screenFor(await getMe());
        if (next !== '/signup-pending') {
          router.replace(next);
        }
      } catch {
        // 연결이 안 되면 이 화면에 그대로 있다. 다음에 앱을 열 때 다시 본다. 401이면 API 클라이언트가 로그인 화면으로 보낸다
      }
    };
    void check();
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        void check();
      }
    });
    return () => subscription.remove();
  }, []);

  return (
    <Screen>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          가입 승인을 기다리고 있어요
        </AppText>
        <AppText>코치가 승인하면 바로 시작할 수 있어요.</AppText>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { flex: 1, justifyContent: 'center', gap: 12 },
});

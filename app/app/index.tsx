import { router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';

import { ApiError } from '@/api/client';
import { loadTokens } from '@/api/tokens';
import { getMe } from '@/api/users';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { screenFor } from '@/routes';
import { colors } from '@/theme/colors';

/** 앱을 켜면 로그인 상태와 가입 상태를 보고 첫 화면으로 보낸다. */
export default function Index() {
  const [error, setError] = useState<string | null>(null);

  const start = useCallback(async () => {
    setError(null);
    try {
      // 휴대폰 저장소 오류도 아래 catch로 보내 다시 시도 버튼을 띄운다
      if ((await loadTokens()) === null) {
        router.replace('/login');
        return;
      }
      router.replace(screenFor(await getMe()));
    } catch (e) {
      // 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다
      if (!(e instanceof ApiError && e.status === 401)) {
        setError(e instanceof ApiError ? e.message : '잠시 후 다시 시도해 주세요');
      }
    }
  }, []);

  useEffect(() => {
    void start();
  }, [start]);

  return (
    <Screen>
      <View style={styles.center}>
        {error === null ? (
          <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
        ) : (
          <>
            <AppText accessibilityLiveRegion="polite" style={styles.message}>
              {error}
            </AppText>
            <AppButton label="다시 시도" onPress={() => void start()} />
          </>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  center: { flex: 1, justifyContent: 'center', gap: 16 },
  message: { textAlign: 'center' },
});

import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { DEV_ACCOUNTS, devLogin, type DevAccount } from '@/api/auth';
import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { screenFor } from '@/routes';
import { colors } from '@/theme/colors';

const DEV_LABELS: Record<DevAccount, string> = {
  coach: '코치로 들어가기',
  coachee1: '피코칭자 1로 들어가기',
  coachee2: '피코칭자 2로 들어가기',
  newbie: '새로 가입하는 사람으로 들어가기',
};

/** 로그인 화면. 소셜 로그인은 7단계에서 넣고, 지금은 개발 모드에서만 테스트 계정 버튼이 있다. */
export default function LoginScreen() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const login = async (account: DevAccount) => {
    setBusy(true);
    setError(null);
    try {
      router.replace(screenFor(await devLogin(account)));
    } catch (e) {
      // 401은 로그인 도중 계정이 지워진 드문 경우다. 서버 문구(로그인이 필요해요) 대신 다시 시도를 권한다
      setError(e instanceof ApiError && e.status !== 401 ? e.message : RETRY_LATER_MESSAGE);
      setBusy(false);
    }
  };

  return (
    <Screen>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          kompass
        </AppText>
        {__DEV__ && (
          <View style={styles.buttons}>
            <AppText>테스트 계정 (개발 모드)</AppText>
            {DEV_ACCOUNTS.map((account) => (
              <AppButton
                key={account}
                label={DEV_LABELS[account]}
                disabled={busy}
                onPress={() => void login(account)}
              />
            ))}
          </View>
        )}
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { flex: 1, justifyContent: 'center', gap: 24 },
  buttons: { gap: 12 },
  error: { color: colors.orange },
});

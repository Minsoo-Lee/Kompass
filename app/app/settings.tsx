import { useEffect, useRef, useState } from 'react';
import { Alert, StyleSheet, View } from 'react-native';

import { logout } from '@/api/auth';
import { ApiError, goToLogin, RETRY_LATER_MESSAGE } from '@/api/client';
import { deleteMe, getMe } from '@/api/users';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import type { User } from '@/types/user';

/** 로그아웃 (F6, 코치와 피코칭자), 탈퇴 (F5, 피코칭자만). */
export default function SettingsScreen() {
  const [role, setRole] = useState<User['role'] | null>(null);
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getMe()
      .then((me) => setRole(me.role))
      .catch((e: unknown) => {
        // 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다
        if (!(e instanceof ApiError && e.status === 401)) {
          setError(e instanceof ApiError ? e.message : RETRY_LATER_MESSAGE);
        }
      });
  }, []);

  /** 두 번 눌러도 한 번만 한다. */
  const run = async (task: () => Promise<void>) => {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    try {
      await task();
    } finally {
      busyRef.current = false;
      setBusy(false);
    }
  };

  const signOut = () =>
    run(async () => {
      try {
        await logout();
      } catch {
        // 서버에 닿지 못해도 휴대폰의 토큰은 이미 지웠다
      }
      goToLogin();
    });

  const withdraw = () =>
    run(async () => {
      try {
        await deleteMe();
        goToLogin();
      } catch (e) {
        if (!(e instanceof ApiError && e.status === 401)) {
          setError(e instanceof ApiError ? e.message : RETRY_LATER_MESSAGE);
        }
      }
    });

  const confirmWithdraw = () => {
    Alert.alert('정말 탈퇴할까요?', '계정과 계획, 기록, 복기, 응원글이 모두 지워져요. 되돌릴 수 없어요.', [
      { text: '취소', style: 'cancel' },
      { text: '탈퇴', style: 'destructive', onPress: () => void withdraw() },
    ]);
  };

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          설정
        </AppText>
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        <AppButton label="로그아웃" disabled={busy} onPress={() => void signOut()} />
        {role === 'COACHEE' && <AppButton label="탈퇴" disabled={busy} onPress={confirmWithdraw} />}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  error: { color: colors.orange },
});

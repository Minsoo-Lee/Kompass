import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { approveSignup, getSignups, rejectSignup } from '@/api/signups';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import type { Signup } from '@/types/signup';

/** 서버는 한국 시간으로 보낸다 ("2026-11-25T21:30:00+09:00"). 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
function formatRequestedAt(requestedAt: string): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(requestedAt);
  return m ? `${m[1]}년 ${Number(m[2])}월 ${Number(m[3])}일 ${m[4]}:${m[5]}` : requestedAt;
}

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** 코치가 가입 대기 중인 사람을 승인하거나 거절한다 (F4). */
export default function SignupApprovalScreen() {
  const [signups, setSignups] = useState<Signup[] | null>(null);
  const [busy, setBusy] = useState(false);
  // 화면이 다시 그려지기 전에 두 번 눌러도 한 번만 보낸다
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      setSignups(await getSignups());
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const handle = async (signup: Signup, action: (userId: number) => Promise<unknown>) => {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    try {
      await action(signup.userId);
      setSignups((list) => list?.filter((s) => s.userId !== signup.userId) ?? null);
    } catch (e) {
      setError(messageOf(e));
      // 이미 처리됐거나 없어진 사람이다. 지금 목록을 다시 읽는다
      if (e instanceof ApiError && (e.code === 'NOT_PENDING_SIGNUP' || e.code === 'NOT_FOUND')) {
        await load();
      }
    } finally {
      busyRef.current = false;
      setBusy(false);
    }
  };

  const confirmApprove = (signup: Signup) => {
    Alert.alert('가입을 승인할까요?', `${signup.realName}님이 앱을 쓸 수 있게 돼요.`, [
      { text: '취소', style: 'cancel' },
      { text: '승인', onPress: () => void handle(signup, approveSignup) },
    ]);
  };

  const confirmReject = (signup: Signup) => {
    Alert.alert('가입을 거절할까요?', `${signup.realName}님의 계정이 지워져요. 되돌릴 수 없어요.`, [
      { text: '취소', style: 'cancel' },
      { text: '거절', style: 'destructive', onPress: () => void handle(signup, rejectSignup) },
    ]);
  };

  const retry = () => {
    setError(null);
    void load();
  };

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          가입 승인
        </AppText>
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        {signups === null ? (
          error === null ? (
            <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
          ) : (
            <AppButton label="다시 시도" onPress={retry} />
          )
        ) : signups.length === 0 ? (
          <AppText>가입을 기다리는 사람이 없어요.</AppText>
        ) : (
          signups.map((signup) => (
            <View key={signup.userId} style={styles.card}>
              <AppText style={styles.name}>{signup.realName}</AppText>
              <AppText>{formatRequestedAt(signup.requestedAt)} 요청</AppText>
              <View style={styles.buttons}>
                <View style={styles.button}>
                  <AppButton label="승인" disabled={busy} onPress={() => confirmApprove(signup)} />
                </View>
                <View style={styles.button}>
                  <AppButton label="거절" disabled={busy} onPress={() => confirmReject(signup)} />
                </View>
              </View>
            </View>
          ))
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  error: { color: colors.orange },
  card: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 8 },
  name: { fontWeight: '700', fontSize: 18 },
  buttons: { flexDirection: 'row', gap: 12 },
  button: { flex: 1 },
});

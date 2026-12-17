import { router } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, StyleSheet, TextInput, View } from 'react-native';

import { ApiError, messageOf } from '@/api/client';
import { getCurrentPlan, submitReview } from '@/api/plans';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { addDays, koreaToday } from '@/koreaDate';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import type { FieldError } from '@/types/error';
import type { Plan } from '@/types/plan';

const CONTENT_MAX = 2000;

/** 복기 쓰기 (F17). 복기 대기인 지금 계획에 한 번만 낼 수 있고, 내면 고칠 수 없다. */
export default function ReviewWriteScreen() {
  const [plan, setPlan] = useState<Plan | null>(null);
  const [content, setContent] = useState('');
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldError[]>([]);

  const load = useCallback(async () => {
    try {
      const { plan: current } = await getCurrentPlan();
      if (current === null || current.phase !== 'REVIEW_PENDING') {
        // 그 사이 단계가 바뀌었다. 홈이 지금 상태의 카드를 보여 준다
        Alert.alert('지금은 복기를 쓸 수 없어요.', undefined, [{ text: '확인', onPress: () => router.back() }]);
        return;
      }
      setPlan(current);
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const filled = content.trim() !== '';

  const submit = async () => {
    if (busyRef.current || plan === null || !filled) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    setFieldErrors([]);
    try {
      await submitReview(plan.id, content.trim());
      // 홈으로 돌아가면 홈이 새로 읽어 응원 대기 카드를 보여 준다
      router.back();
      return;
    } catch (e) {
      if (e instanceof ApiError && (e.code === 'REVIEW_NOT_AVAILABLE' || e.code === 'NOT_FOUND')) {
        Alert.alert(e.message, undefined, [{ text: '확인', onPress: () => router.back() }]);
      } else {
        if (e instanceof ApiError) {
          setFieldErrors(e.fieldErrors);
        }
        // 쓴 글은 지우지 않는다. 다시 누르면 그대로 보낸다
        setError(messageOf(e));
      }
    }
    busyRef.current = false;
    setBusy(false);
  };

  const confirmSubmit = () => {
    // 종료일 다음 날에는 어제(종료일) 기록을 아직 쓸 수 있지만, 복기를 내면 막힌다
    const yesterdayOpen = plan?.endDate != null && koreaToday() === addDays(plan.endDate, 1);
    const message = yesterdayOpen
      ? '내고 나면 고칠 수 없고, 어제 기록도 더 쓸 수 없어요.'
      : '내고 나면 고칠 수 없어요.';
    Alert.alert('복기를 낼까요?', message, [
      { text: '취소', style: 'cancel' },
      { text: '제출', onPress: () => void submit() },
    ]);
  };

  const retry = () => {
    setError(null);
    void load();
  };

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
          복기 쓰기
        </AppText>

        <View style={styles.goal}>
          <AppText style={styles.label}>목표</AppText>
          <AppText>{plan.goal}</AppText>
        </View>

        <View style={styles.field}>
          <AppText style={styles.label}>복기</AppText>
          <TextInput
            value={content}
            onChangeText={setContent}
            maxLength={CONTENT_MAX}
            multiline
            accessibilityLabel="복기"
            editable={!busy}
            style={styles.input}
          />
          <AppText style={styles.hint}>
            {content.length}/{CONTENT_MAX}자
          </AppText>
        </View>

        {error !== null && (
          <View accessibilityLiveRegion="polite" style={styles.errors}>
            <AppText style={styles.error}>{error}</AppText>
            {fieldErrors.map((f) => (
              <AppText key={f.field} style={styles.error}>
                {f.reason}
              </AppText>
            ))}
          </View>
        )}
        <AppButton label="제출" disabled={busy || !filled} onPress={confirmSubmit} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  field: { gap: 8 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  label: { fontWeight: '700' },
  hint: { fontSize: 14, alignSelf: 'flex-end' },
  errors: { gap: 4 },
  error: { color: colors.orange },
  input: {
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontSize: 16,
    fontFamily: fonts.regular,
    color: colors.navy,
    minHeight: 200,
    textAlignVertical: 'top',
  },
});

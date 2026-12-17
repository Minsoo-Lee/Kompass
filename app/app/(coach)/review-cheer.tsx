import { router, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, StyleSheet, TextInput, View } from 'react-native';

import { ApiError, messageOf } from '@/api/client';
import { getPlan, writeCheer } from '@/api/plans';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import type { FieldError } from '@/types/error';
import type { Plan } from '@/types/plan';

const CONTENT_MAX = 2000;

/** 코치의 복기 보기와 응원글 쓰기 (F18, F21). 응원 대기 계획에 한 번만 쓸 수 있고, 쓰면 고칠 수 없다. */
export default function ReviewCheerScreen() {
  const { planId } = useLocalSearchParams<{ planId?: string }>();
  const [plan, setPlan] = useState<Plan | null>(null);
  const [content, setContent] = useState('');
  const [busy, setBusy] = useState(false);
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldError[]>([]);

  const load = useCallback(async () => {
    try {
      setPlan(await getPlan(Number(planId)));
    } catch (e) {
      setError(messageOf(e));
    }
  }, [planId]);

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
      await writeCheer(plan.id, content.trim());
      // 피코칭자 상세로 돌아가면 상세가 다시 읽어 바뀐 단계를 보여 준다
      router.back();
      return;
    } catch (e) {
      if (e instanceof ApiError && (e.code === 'CHEER_NOT_AVAILABLE' || e.code === 'NOT_FOUND')) {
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
    Alert.alert('응원글을 낼까요?', '내고 나면 고칠 수 없어요.', [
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
              <AppButton label="돌아가기" onPress={() => router.back()} />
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
          복기와 응원글
        </AppText>

        <View style={styles.goal}>
          <AppText style={styles.label}>목표</AppText>
          <AppText>{plan.goal}</AppText>
        </View>

        {plan.phase === 'STOPPED' ? (
          <AppText>중단한 계획이라 복기와 응원글이 없어요.</AppText>
        ) : plan.review === null ? (
          <AppText>아직 복기가 없어요.</AppText>
        ) : (
          <View style={styles.section}>
            <AppText style={styles.label} accessibilityRole="header">
              복기
            </AppText>
            <AppText>{plan.review.content}</AppText>
          </View>
        )}

        {plan.cheer !== null && (
          <View style={styles.cheer}>
            <AppText style={styles.label} accessibilityRole="header">
              내 응원글
            </AppText>
            <AppText>{plan.cheer.content}</AppText>
          </View>
        )}

        {plan.phase === 'CHEER_PENDING' && (
          <>
            <View style={styles.field}>
              <AppText style={styles.label}>응원글</AppText>
              <TextInput
                value={content}
                onChangeText={setContent}
                maxLength={CONTENT_MAX}
                multiline
                accessibilityLabel="응원글"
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
          </>
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 20 },
  field: { gap: 8 },
  section: { gap: 4 },
  goal: { borderLeftWidth: 3, borderLeftColor: colors.green, paddingLeft: 12, gap: 4 },
  cheer: { borderLeftWidth: 3, borderLeftColor: colors.orange, paddingLeft: 12, gap: 4 },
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

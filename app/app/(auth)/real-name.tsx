import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, TextInput, View } from 'react-native';

import { ApiError } from '@/api/client';
import { getMe, setName } from '@/api/users';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { screenFor } from '@/routes';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';

const EMPTY_MESSAGE = '실명을 적어 주세요';
const NAME_MAX = 20;

/** 첫 로그인 직후 실명을 한 번 입력한다 (F2). */
export default function RealNameScreen() {
  const [name, setNameText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  // 서버가 이미 실명이 있다고 했으면, 다시 누를 때 저장 대신 지금 상태만 다시 읽는다
  const [nameSaved, setNameSaved] = useState(false);

  const submit = async () => {
    // 서버와 같이 앞뒤 공백을 지운다. 20자 넘게는 입력 칸이 막는다
    const realName = name.trim();
    if (!nameSaved && realName.length < 1) {
      setError(EMPTY_MESSAGE);
      return;
    }
    setBusy(true);
    setError(null);
    try {
      if (nameSaved) {
        router.replace(screenFor(await getMe()));
        return;
      }
      await setName(realName);
      router.replace('/signup-pending');
    } catch (e) {
      if (e instanceof ApiError && e.code === 'NAME_ALREADY_SET') {
        setNameSaved(true);
        // 이미 저장됐다 (다시 보낸 요청, 다른 기기). 지금 상태에 맞는 화면으로 간다
        try {
          router.replace(screenFor(await getMe()));
          return;
        } catch {
          // 상태를 못 읽으면 아래에서 문구만 보여 준다
        }
      }
      if (e instanceof ApiError) {
        setError(e.fieldErrors.find((f) => f.field === 'realName')?.reason ?? e.message);
      } else {
        setError('잠시 후 다시 시도해 주세요');
      }
      setBusy(false);
    }
  };

  return (
    <Screen>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          실명을 알려 주세요
        </AppText>
        <AppText>코치가 누구인지 알아볼 수 있게 실제 이름을 적어 주세요. 한 번 적으면 바꿀 수 없어요.</AppText>
        <TextInput
          value={name}
          onChangeText={setNameText}
          maxLength={NAME_MAX}
          onSubmitEditing={() => void submit()}
          accessibilityLabel="실명"
          autoComplete="name"
          textContentType="name"
          returnKeyType="done"
          editable={!busy}
          style={styles.input}
        />
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        <AppButton label="확인" disabled={busy} onPress={() => void submit()} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  input: {
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontSize: 16,
    fontFamily: fonts.regular,
    color: colors.navy,
  },
  error: { color: colors.orange },
});

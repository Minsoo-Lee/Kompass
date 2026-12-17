import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import { FontProvider } from '@/theme/FontProvider';

const withBackButton = {
  headerShown: true,
  title: '',
  headerBackButtonDisplayMode: 'minimal',
  headerShadowVisible: false,
  headerStyle: { backgroundColor: colors.background },
  headerTintColor: colors.navy,
  headerTitleStyle: { fontFamily: fonts.bold, color: colors.navy },
} as const;

export default function RootLayout() {
  return (
    <FontProvider>
      <StatusBar style="dark" />
      <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background } }}>
        {/* 뒤로 버튼이 보이게 제목 줄을 켠다. 제목은 화면 안의 큰 제목 하나만 둔다 */}
        <Stack.Screen name="(coach)/signup-approval" options={withBackButton} />
        <Stack.Screen name="(coach)/plan-approval" options={withBackButton} />
        <Stack.Screen name="(coach)/coachee-detail" options={withBackButton} />
        <Stack.Screen name="(coach)/review-cheer" options={withBackButton} />
        <Stack.Screen name="(coachee)/plan-edit" options={withBackButton} />
        <Stack.Screen name="(coachee)/today-record" options={withBackButton} />
        <Stack.Screen name="(coachee)/my-records" options={withBackButton} />
        <Stack.Screen name="(coachee)/past-plans" options={withBackButton} />
        <Stack.Screen name="(coachee)/past-plan" options={withBackButton} />
        <Stack.Screen name="settings" options={withBackButton} />
      </Stack>
    </FontProvider>
  );
}

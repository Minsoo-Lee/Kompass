import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import { colors } from '@/theme/colors';
import { FontProvider } from '@/theme/FontProvider';

export default function RootLayout() {
  return (
    <FontProvider>
      <StatusBar style="dark" />
      <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background } }} />
    </FontProvider>
  );
}

import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';

export default function HomeScreen() {
  return (
    <Screen>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          홈
        </AppText>
        <AppButton label="설정" onPress={() => router.push('/settings')} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
});

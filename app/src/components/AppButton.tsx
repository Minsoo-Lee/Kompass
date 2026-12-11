import { Pressable, StyleSheet } from 'react-native';

import { colors } from '@/theme/colors';

import { AppText } from './AppText';

type AppButtonProps = {
  label: string;
  onPress: () => void;
  disabled?: boolean;
};

/** 화면 너비에 맞춰 늘어나는 버튼. 글이 길거나 커지면 줄을 바꾼다. */
export function AppButton({ label, onPress, disabled = false }: AppButtonProps) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [styles.button, (pressed || disabled) && styles.dim]}
    >
      <AppText style={styles.label}>{label}</AppText>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    backgroundColor: colors.navy,
    borderRadius: 12,
    paddingVertical: 14,
    paddingHorizontal: 16,
    alignItems: 'center',
  },
  dim: { opacity: 0.6 },
  label: { color: colors.background, fontWeight: '700', textAlign: 'center' },
});

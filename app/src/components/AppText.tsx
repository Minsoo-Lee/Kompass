import { StyleSheet, Text, type TextProps } from 'react-native';

import { colors } from '@/theme/colors';
import { useFontReady } from '@/theme/FontProvider';
import { fonts } from '@/theme/fonts';

type AppTextProps = TextProps & {
  variant?: 'body' | 'title';
};

/** 앱의 모든 글은 이 부품으로 보여준다. 줄 높이를 고정하지 않아 큰 글자에서도 잘리지 않는다. */
export function AppText({ variant = 'body', style, ...props }: AppTextProps) {
  const fontReady = useFontReady();
  const isTitle = variant === 'title';

  const fontStyle = fontReady
    ? { fontFamily: isTitle ? fonts.bold : fonts.regular }
    : { fontWeight: isTitle ? ('700' as const) : ('400' as const) };

  return <Text {...props} style={[styles.base, isTitle && styles.title, fontStyle, style]} />;
}

const styles = StyleSheet.create({
  base: { color: colors.navy, fontSize: 16 },
  title: { fontSize: 24 },
});

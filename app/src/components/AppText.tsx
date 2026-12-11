import { StyleSheet, Text, type TextProps, type TextStyle } from 'react-native';

import { colors } from '@/theme/colors';
import { useFontReady } from '@/theme/FontProvider';
import { fonts } from '@/theme/fonts';

type AppTextProps = TextProps & {
  variant?: 'body' | 'title';
};

const BOLD_WORDS = new Set(['bold', 'semibold', 'condensedBold', 'heavy', 'black']);

/** 600 이상이면 굵게. 글꼴 파일은 400과 700 두 가지만 있다. */
function isBold(weight: TextStyle['fontWeight']): boolean {
  return BOLD_WORDS.has(String(weight)) || Number(weight) >= 600;
}

/**
 * 앱의 모든 글은 이 부품으로 보여준다. 줄 높이를 고정하지 않아 큰 글자에서도 잘리지 않는다.
 * style의 fontWeight도 맞는 굵기의 Noto Sans KR 파일로 바꾼다.
 */
export function AppText({ variant = 'body', style, ...props }: AppTextProps) {
  const fontReady = useFontReady();
  const isTitle = variant === 'title';
  const bold = isBold(StyleSheet.flatten(style)?.fontWeight ?? (isTitle ? '700' : '400'));

  // 글꼴 파일에 굵기가 들어 있어 fontWeight는 기본으로 둔다. 안드로이드가 다른 글꼴로 바꾸지 않게 한다
  const fontStyle: TextStyle = fontReady
    ? { fontFamily: bold ? fonts.bold : fonts.regular, fontWeight: 'normal' }
    : { fontWeight: bold ? '700' : '400' };

  return <Text {...props} style={[styles.base, isTitle && styles.title, style, fontStyle]} />;
}

const styles = StyleSheet.create({
  base: { color: colors.navy, fontSize: 16 },
  title: { fontSize: 24 },
});

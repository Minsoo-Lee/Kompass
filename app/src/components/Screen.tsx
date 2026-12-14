import type { ReactNode } from 'react';
import { KeyboardAvoidingView, ScrollView, type ScrollViewProps, StyleSheet } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { colors } from '@/theme/colors';

/**
 * 모든 화면의 바깥 틀. 안전 영역, 스크롤, 키보드 가림 방지를 맡는다.
 * header: 위에 제목 줄이 있는 화면. 제목 줄이 이미 위쪽 안전 영역을 비우므로 위는 비우지 않는다.
 * refreshControl: 당겨서 새로고침을 쓰는 화면만 넘긴다.
 */
export function Screen({
  children,
  header = false,
  refreshControl,
}: {
  children: ReactNode;
  header?: boolean;
  refreshControl?: ScrollViewProps['refreshControl'];
}) {
  return (
    <SafeAreaView style={styles.fill} edges={header ? ['right', 'bottom', 'left'] : undefined}>
      <KeyboardAvoidingView behavior="padding" style={styles.fill}>
        <ScrollView
          contentContainerStyle={styles.content}
          keyboardShouldPersistTaps="handled"
          refreshControl={refreshControl}
        >
          {children}
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1, backgroundColor: colors.background },
  content: { flexGrow: 1, padding: 20 },
});

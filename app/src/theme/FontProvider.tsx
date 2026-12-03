import { useFonts } from 'expo-font';
import { createContext, useContext, type ReactNode } from 'react';

import { fontFiles } from './fonts';

const FontReadyContext = createContext(false);

/** 글꼴을 다 불러왔는지 알려 준다. 불러오는 중이거나 실패했으면 false. */
export function useFontReady(): boolean {
  return useContext(FontReadyContext);
}

/**
 * 글꼴을 기다리지 않고 화면부터 보여준다.
 * 불러오는 중이거나 실패하면 휴대폰 기본 글꼴로 보인다.
 */
export function FontProvider({ children }: { children: ReactNode }) {
  const [loaded] = useFonts(fontFiles);

  return <FontReadyContext value={loaded}>{children}</FontReadyContext>;
}

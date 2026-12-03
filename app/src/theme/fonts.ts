import { NotoSansKR_400Regular } from '@expo-google-fonts/noto-sans-kr/400Regular';
import { NotoSansKR_700Bold } from '@expo-google-fonts/noto-sans-kr/700Bold';

/** 글꼴 이름. 글 부품(AppText)이 쓴다. */
export const fonts = {
  regular: 'NotoSansKR_400Regular',
  bold: 'NotoSansKR_700Bold',
} as const;

/** 앱을 켤 때 불러올 글꼴 파일. 굵기마다 파일이 커서 쓰는 것만 넣는다. */
export const fontFiles = {
  [fonts.regular]: NotoSansKR_400Regular,
  [fonts.bold]: NotoSansKR_700Bold,
};

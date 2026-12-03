import { Redirect } from 'expo-router';

/** 앱을 켜면 로그인 화면부터 보여준다. */
export default function Index() {
  return <Redirect href="/login" />;
}

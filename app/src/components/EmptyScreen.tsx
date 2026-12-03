import { AppText } from './AppText';
import { Screen } from './Screen';

/** 아직 내용이 없는 화면. 이름만 보여준다. */
export function EmptyScreen({ name }: { name: string }) {
  return (
    <Screen>
      <AppText variant="title" accessibilityRole="header">
        {name}
      </AppText>
    </Screen>
  );
}

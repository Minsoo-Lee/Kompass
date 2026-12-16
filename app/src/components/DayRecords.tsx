import { StyleSheet, View } from 'react-native';

import { addDays, koreaToday } from '@/koreaDate';
import { colors } from '@/theme/colors';
import type { Task } from '@/types/plan';
import type { DailyRecord } from '@/types/record';

import { AppText } from './AppText';

/** "2026-11-26"을 "11월 26일"로. 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
export function formatDate(date: string): string {
  const m = /^\d{4}-(\d{2})-(\d{2})/.exec(date);
  return m ? `${Number(m[1])}월 ${Number(m[2])}일` : '';
}

/** 시작일부터 오늘까지, 종료일을 넘지 않는 날짜들. 오름차순. "YYYY-MM-DD"는 글자 비교가 날짜 비교와 같다. */
function recordDates(startDate: string, endDate: string, today: string): string[] {
  const last = today < endDate ? today : endDate;
  const dates: string[] = [];
  for (let d = startDate; d <= last; d = addDays(d, 1)) {
    dates.push(d);
  }
  return dates;
}

/**
 * 날마다 점수와 하루 한마디 (F16, F21). 보기만 한다.
 * 시작일부터 오늘까지 모든 날을 보여 주고, 기록이 없는 날은 "기록 없음"이다 (PRD 4장 빈 날).
 */
export function DayRecords({
  startDate,
  endDate,
  tasks,
  records,
}: {
  startDate: string;
  endDate: string;
  /** position 순 */
  tasks: Task[];
  records: DailyRecord[];
}) {
  const byDate = new Map(records.map((r) => [r.date, r]));
  return recordDates(startDate, endDate, koreaToday()).map((date, i) => {
    const record = byDate.get(date);
    return (
      <View key={date} style={styles.day}>
        <AppText style={styles.label} accessibilityRole="header" accessibilityLabel={`${formatDate(date)} ${i + 1}일째`}>
          {formatDate(date)} · {i + 1}일째
        </AppText>
        {record === undefined ? (
          <AppText style={styles.empty}>기록 없음</AppText>
        ) : (
          <>
            {tasks.map((task) => {
              const score = record.scores.find((s) => s.taskId === task.id);
              return (
                <View
                  key={task.id}
                  style={styles.row}
                  accessible
                  accessibilityLabel={score === undefined ? `${task.title} 기록 없음` : `${task.title} ${score.score}점`}
                >
                  <AppText style={styles.task}>{task.title}</AppText>
                  <AppText style={styles.score}>{score === undefined ? '기록 없음' : `${score.score}점`}</AppText>
                </View>
              );
            })}
            <AppText>{record.comment}</AppText>
          </>
        )}
      </View>
    );
  });
}

const styles = StyleSheet.create({
  label: { fontWeight: '700' },
  day: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 8 },
  // 큰 글자에서 할 일 이름이 길면 줄을 바꾸고, 점수는 오른쪽에 붙는다
  row: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', gap: 8 },
  task: { flexShrink: 1 },
  score: { fontWeight: '700' },
  empty: { color: colors.darkGreen },
});

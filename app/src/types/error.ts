/** API 명세 12장의 에러 코드. */
export const ERROR_CODES = [
  'VALIDATION_ERROR',
  'UNSUPPORTED_PROVIDER',
  'RECORD_DATE_NOT_ALLOWED',
  'SCORES_INCOMPLETE',
  'UNAUTHORIZED',
  'TOKEN_EXPIRED',
  'INVALID_SOCIAL_TOKEN',
  'INVALID_REFRESH_TOKEN',
  'FORBIDDEN',
  'SIGNUP_NOT_APPROVED',
  'COACH_CANNOT_WITHDRAW',
  'NOT_FOUND',
  'NAME_ALREADY_SET',
  'NOT_PENDING_SIGNUP',
  'PLAN_ALREADY_EXISTS',
  'PLAN_NOT_REJECTED',
  'PLAN_NOT_STOPPABLE',
  'PLAN_NOT_PENDING',
  'PLAN_NOT_RECORDABLE',
  'REVIEW_NOT_AVAILABLE',
  'CHEER_NOT_AVAILABLE',
  'INTERNAL_ERROR',
] as const;

export type ErrorCode = (typeof ERROR_CODES)[number];

export type FieldError = {
  field: string;
  reason: string;
};

/** API 명세 0장의 에러 응답. fieldErrors는 VALIDATION_ERROR일 때만 온다. */
export type ErrorResponse = {
  code: ErrorCode;
  message: string;
  fieldErrors?: FieldError[];
};

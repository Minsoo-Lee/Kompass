import { ERROR_CODES, type ErrorCode, type ErrorResponse, type FieldError } from '@/types/error';

/** 안드로이드 에뮬레이터에서 맥의 로컬 서버를 가리키는 주소. */
const DEFAULT_API_URL = 'http://10.0.2.2:8080';
/** 요청을 시작해서 본문을 다 받을 때까지 기다리는 시간 (밀리초). */
const TIMEOUT_MS = 10_000;
const RETRY_LATER_MESSAGE = '잠시 후 다시 시도해 주세요';

// EXPO_PUBLIC_ 값은 점으로 이어 적어야 앱에 들어간다.
const API_URL = (process.env.EXPO_PUBLIC_API_URL?.trim() || DEFAULT_API_URL).replace(/\/+$/, '');

type ApiErrorDetail = {
  status: number | null;
  code: ErrorCode | null;
  message: string;
  fieldErrors?: FieldError[];
};

/** 서버 호출이 실패하면 던지는 오류. message는 화면에 그대로 보여줄 수 있다. */
export class ApiError extends Error {
  /** HTTP 상태. 서버에서 응답이 없으면 null. */
  readonly status: number | null;
  /** 서버가 준 에러 코드. 정해진 모양의 응답이 아니면 null. */
  readonly code: ErrorCode | null;
  readonly fieldErrors: FieldError[];

  constructor({ status, code, message, fieldErrors = [] }: ApiErrorDetail) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

type RequestOptions = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
};

/**
 * 서버를 부른다. path는 '/api/...'로 시작한다.
 * 본문이 없는 성공 응답이면 undefined를 준다. 이때 T는 void로 적는다.
 */
export async function request<T>(path: string, { method = 'GET', body }: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  const init: RequestInit = { method, headers };
  if (body !== undefined) {
    init.body = JSON.stringify(body);
  }

  let status: number;
  let ok: boolean;
  let text: string;
  try {
    ({ status, ok, text } = await fetchText(`${API_URL}${path}`, init));
  } catch {
    // 서버가 꺼져 있거나, 응답을 받다가 끊기거나, 제한 시간을 넘긴 경우
    throw new ApiError({ status: null, code: null, message: RETRY_LATER_MESSAGE });
  }

  const data = parseJson(text);

  if (!ok) {
    if (isErrorResponse(data)) {
      const { code, message, fieldErrors } = data;
      throw new ApiError({ status, code, message, fieldErrors: fieldErrors ?? [] });
    }
    // JSON이 아니거나 약속한 모양이 아닌 오류 응답 (예: HTML 400)
    throw new ApiError({ status, code: null, message: RETRY_LATER_MESSAGE });
  }

  if (text.trim() === '') {
    return undefined as T;
  }
  if (data === undefined) {
    // 성공 응답인데 JSON이 아니다 (예: 다른 서버의 HTML)
    throw new ApiError({ status, code: null, message: RETRY_LATER_MESSAGE });
  }
  return data as T;
}

/** 본문까지 다 받는다. 제한 시간을 넘으면 요청을 취소하고 오류를 던진다. */
async function fetchText(
  url: string,
  init: RequestInit,
): Promise<{ status: number; ok: boolean; text: string }> {
  const controller = new AbortController();
  let timer: ReturnType<typeof setTimeout> | undefined;

  const timeout = new Promise<never>((_, reject) => {
    timer = setTimeout(() => {
      // 취소해도 본문 받기가 끝나지 않을 수 있으니 여기서도 바로 끝낸다
      reject(new Error('timeout'));
      controller.abort();
    }, TIMEOUT_MS);
  });

  const receive = async () => {
    const response = await fetch(url, { ...init, signal: controller.signal });
    const text = await response.text();
    return { status: response.status, ok: response.ok, text };
  };

  try {
    return await Promise.race([receive(), timeout]);
  } finally {
    clearTimeout(timer);
  }
}

/** JSON이 아니면 undefined를 준다. */
function parseJson(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}

function isErrorResponse(data: unknown): data is ErrorResponse {
  if (!isObject(data)) {
    return false;
  }
  return (
    ERROR_CODES.some((code) => code === data.code) &&
    typeof data.message === 'string' &&
    // 서버가 값이 없을 때 null로 보내도 받는다
    (data.fieldErrors == null ||
      (Array.isArray(data.fieldErrors) && data.fieldErrors.every(isFieldError)))
  );
}

function isFieldError(data: unknown): data is FieldError {
  return isObject(data) && typeof data.field === 'string' && typeof data.reason === 'string';
}

function isObject(data: unknown): data is Record<string, unknown> {
  return typeof data === 'object' && data !== null;
}

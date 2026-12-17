import { router } from 'expo-router';

import { ERROR_CODES, type ErrorCode, type FieldError } from '@/types/error';
import type { TokenPair } from '@/types/user';

import { clearTokens, loadTokens, saveTokens } from './tokens';

/** 개발 모드에서만 쓰는 기본 주소. 안드로이드 에뮬레이터에서 맥의 로컬 서버를 가리킨다. */
const DEFAULT_API_URL = 'http://10.0.2.2:8080';
/** 요청을 시작해서 본문을 다 받을 때까지 기다리는 시간 (밀리초). */
const TIMEOUT_MS = 10_000;
export const RETRY_LATER_MESSAGE = '잠시 후 다시 시도해 주세요';
const LOGIN_AGAIN_MESSAGE = '다시 로그인해 주세요';

// EXPO_PUBLIC_ 값은 점으로 이어 적어야 앱에 들어간다.
const API_URL = resolveApiUrl(process.env.EXPO_PUBLIC_API_URL);

function resolveApiUrl(value: string | undefined): string {
  const url = value?.trim() || (__DEV__ ? DEFAULT_API_URL : '');
  if (url === '') {
    // 출시용에서 주소를 빠뜨리면 엉뚱한 곳을 부르지 않고 켜질 때 바로 멈춘다
    throw new Error('EXPO_PUBLIC_API_URL is required in release builds');
  }
  return url.replace(/\/+$/, '');
}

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

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
export function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

type RequestOptions = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  /**
   * 보낼 때마다 본문을 새로 만든다. 진행 중인 토큰 갱신이 있으면 끝난 뒤에 만든다.
   * 로그아웃처럼 그 순간 저장된 리프레시 토큰을 보내야 할 때 body 대신 쓴다.
   */
  makeBody?: () => Promise<unknown>;
  /** false면 토큰을 붙이지 않는다 (로그인처럼 공개 주소). 기본 true. */
  auth?: boolean;
};

/**
 * 서버를 부른다. path는 '/api/...'로 시작한다.
 * 본문이 없는 성공 응답이면 undefined를 준다. 이때 T는 void로 적는다.
 * 액세스 토큰이 만료되면 한 번 갱신하고 다시 보낸다. 로그인이 끝났으면 토큰을 지우고 로그인 화면으로 보낸다.
 */
export async function request<T>(path: string, { method = 'GET', body, makeBody, auth = true }: RequestOptions = {}): Promise<T> {
  if (!auth) {
    return send<T>(path, method, body, null);
  }
  const bodyNow = async () => (makeBody ? makeBody() : body);
  if (makeBody) {
    // 갱신이 끝나기 전에 읽으면 곧 지워질 리프레시 토큰을 보낸다
    await refreshing?.catch(() => undefined);
  }

  const sentToken = (await loadTokens())?.accessToken ?? null;
  try {
    return await send<T>(path, method, await bodyNow(), sentToken);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) {
      throw error;
    }
    if (error.code !== 'TOKEN_EXPIRED') {
      // 토큰이 없거나 잘못됐거나, 계정이 지워졌다 (가입 거절, 탈퇴)
      await endSession();
      throw error;
    }
  }

  // 그 사이 다른 요청이 이미 갱신했으면 새 토큰으로 바로 다시 보낸다
  const current = (await loadTokens())?.accessToken ?? null;
  const accessToken = current !== null && current !== sentToken ? current : await refreshOnce();
  try {
    // 갱신으로 리프레시 토큰이 바뀌었으면 makeBody가 새 것을 넣는다
    return await send<T>(path, method, await bodyNow(), accessToken);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      await endSession();
    }
    throw error;
  }
}

let refreshing: Promise<string> | null = null;

/** 여러 요청이 동시에 만료돼도 갱신은 한 번만 한다. 서버는 리프레시 토큰을 한 번만 받는다. */
function refreshOnce(): Promise<string> {
  refreshing ??= refresh().finally(() => {
    refreshing = null;
  });
  return refreshing;
}

/** 새 액세스 토큰을 준다. 실패하면 ApiError를 던진다. */
async function refresh(): Promise<string> {
  const refreshToken = (await loadTokens())?.refreshToken;
  if (!refreshToken) {
    await endSession();
    throw new ApiError({ status: 401, code: 'UNAUTHORIZED', message: LOGIN_AGAIN_MESSAGE });
  }
  try {
    const tokens = await send<TokenPair>('/api/auth/refresh', 'POST', { refreshToken }, null);
    await saveTokens(tokens);
    return tokens.accessToken;
  } catch (error) {
    // 서버가 리프레시 토큰을 거절했을 때만 로그인을 끝낸다. 서버가 꺼져 있거나 5xx면 토큰을 그대로 둔다
    if (error instanceof ApiError && (error.status === 400 || error.status === 401)) {
      await endSession();
    }
    throw error;
  }
}

/** 토큰을 지우고 로그인 화면으로 보낸다. */
async function endSession(): Promise<void> {
  await clearTokens();
  goToLogin();
}

/** 로그인 화면으로 간다. 쌓인 앞 화면을 모두 닫아서 뒤로 가기로 돌아가지 못하게 한다. */
export function goToLogin(): void {
  // 쌓인 화면이 없으면 (앱을 막 켰을 때) 닫을 것이 없다
  if (router.canDismiss()) {
    router.dismissAll();
  }
  router.replace('/login');
}

async function send<T>(
  path: string,
  method: NonNullable<RequestOptions['method']>,
  body: unknown,
  accessToken: string | null,
): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (accessToken !== null) {
    headers.Authorization = `Bearer ${accessToken}`;
  }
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
    throw toApiError(status, data);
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

/** 서버가 준 message가 있으면 모르는 code여도 그 문구를 보여준다 (code는 null). */
function toApiError(status: number, data: unknown): ApiError {
  if (!isObject(data) || typeof data.message !== 'string' || data.message.trim() === '') {
    // JSON이 아니거나 약속한 모양이 아닌 오류 응답 (예: HTML 400)
    return new ApiError({ status, code: null, message: RETRY_LATER_MESSAGE });
  }
  const code = ERROR_CODES.find((known) => known === data.code) ?? null;
  // 서버가 값이 없을 때 null로 보내도 받는다
  const fieldErrors = Array.isArray(data.fieldErrors) ? data.fieldErrors.filter(isFieldError) : [];
  return new ApiError({ status, code, message: data.message, fieldErrors });
}

function isFieldError(data: unknown): data is FieldError {
  return isObject(data) && typeof data.field === 'string' && typeof data.reason === 'string';
}

function isObject(data: unknown): data is Record<string, unknown> {
  return typeof data === 'object' && data !== null;
}

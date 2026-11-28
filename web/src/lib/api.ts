import type { Growth, HistoryEntry } from "../data/children";
// Calls to the Balamitra API (API Gateway + Lambda + Amazon Bedrock).
// Only de-identified payloads are ever sent.

export const API_BASE: string =
  (import.meta.env.VITE_API_BASE as string | undefined) ??
  "https://a300xnr3u7.execute-api.ap-southeast-2.amazonaws.com";

export type Lang = "en" | "te" | "hi";
export type Domain = "MOTOR" | "LANGUAGE_COGNITIVE" | "SOCIO_EMOTIONAL" | "SELF_CARE";

export interface Observation { text_en: string; text_local: string; domain: Domain }
export interface ObservationRecord {
  foods: string[];
  weight_kg: number | null;
  height_cm: number | null;
  observations: Observation[];
  primary_domain: Domain | null;
  confidence: number;
}
export interface Engine {
  kind: "cloud" | "offline";
  label: string;
  model_id?: string;
  latency_ms?: number;
}

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

async function request<T>(method: "GET" | "POST", path: string, body?: unknown, token?: string, timeoutMs = 25000): Promise<{ data: T; ms: number }> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  const t0 = performance.now();
  const headers: Record<string, string> = {};
  if (body !== undefined) headers["content-type"] = "application/json";
  if (token) headers.authorization = `Bearer ${token}`;
  try {
    const res = await fetch(API_BASE + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: ctrl.signal,
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new ApiError(res.status, (data as { error?: string }).error ?? `HTTP ${res.status}`);
    return { data: data as T, ms: Math.round(performance.now() - t0) };
  } catch (e) {
    if (e instanceof ApiError) throw e;
    throw new ApiError(0, "network_error");
  } finally {
    clearTimeout(timer);
  }
}

const post = <T,>(path: string, body: unknown) => request<T>("POST", path, body);

export interface ExtractResponse {
  record: ObservationRecord;
  growth: Growth | null;
  engine: { model_id: string; model_latency_ms: number; label: string };
  guardrail: { rewrites: number };
}

export function extractObservation(transcript: string, language: Lang, child: { pid: string; age_months: number; sex: "M" | "F" }) {
  return post<ExtractResponse>("/v1/observations/extract", { transcript, language, child });
}

export interface ParentResponse {
  message: string;
  home_tip: string;
  safety_notice: string;
  engine: { model_id: string; model_latency_ms: number };
  guardrail: { rewrites: number };
}

export function parentMessage(language: Lang, record: {
  age_months: number; sex: "M" | "F"; foods: string[]; observations: string[];
  growth_status: "normal" | "needs_review" | "unknown"; activity?: string;
}) {
  return post<ParentResponse>("/v1/explanations/parent", { language, record });
}

export interface ConnectDotsResponse {
  patterns: { summary: string; evidence: number[] }[];
  suggestion: { activity: string; why: string; domain: Domain | null };
  alternatives: string[];
  safety_notice: string;
  engine: { model_id: string; model_latency_ms: number };
  guardrail: { rewrites: number };
}

export function connectDots(language: Lang, child: { age_months: number; sex: "M" | "F" },
  history: HistoryEntry[], growth?: { waz: number | null; haz: number | null; whz: number | null }) {
  return post<ConnectDotsResponse>("/v1/insights/connect-dots", { language, child, history, growth });
}

// ---- Supervisor dashboard (Cognito-protected) ----
export type Cell = number | "<5";
export interface Counts {
  children: Cell;
  observations: Cell;
  waz: Record<string, Cell>;
  haz: Record<string, Cell>;
  whz: Record<string, Cell>;
  observations_by_domain: Record<string, Cell>;
}
export interface DashboardResponse {
  role: "supervisor" | "worker";
  period: string | null;
  periods: string[];
  synthetic_demo_data: boolean;
  centres: { centre_id: string; mandal: string; period: string; counts: Counts }[];
  mandals: { mandal: string; centres: number; counts: Counts }[];
  total: Counts | null;
  suppression: { threshold: number; rule: string };
}

export function dashboard(token: string, period?: string) {
  const q = period ? `?period=${encodeURIComponent(period)}` : "";
  return request<DashboardResponse>("GET", `/v1/dashboard/aggregates${q}`, undefined, token);
}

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

async function post<T>(path: string, body: unknown, timeoutMs = 25000): Promise<{ data: T; ms: number }> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  const t0 = performance.now();
  try {
    const res = await fetch(API_BASE + path, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(body),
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

export interface ExtractResponse {
  record: ObservationRecord;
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

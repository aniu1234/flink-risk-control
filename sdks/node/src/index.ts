export interface RiskEvent {
  eventId?: string;
  subjectType?: string;
  subjectId: string;
  eventType: string;
  schemaVersion?: string;
  occurredAt?: number;
  payload: Record<string, unknown>;
}
export class RiskFlowClient {
  readonly events = {
    ingest: (event: RiskEvent) =>
      this.post('/openapi/v1/events/ingest', { schemaVersion: 'v1', occurredAt: Date.now(), ...event }),
  };
  readonly decisions = {
    evaluate: (request: Record<string, unknown>) => this.post('/openapi/v1/decisions/evaluate', request),
  };
  constructor(private options: { baseUrl: string; keyId: string; clientSecret: string; timeoutMs?: number }) {}
  private async post(path: string, body: unknown) {
    const c = new AbortController(),
      timer = setTimeout(() => c.abort(), this.options.timeoutMs ?? 3000);
    try {
      const r = await fetch(`${this.options.baseUrl.replace(/\/$/, '')}${path}`, {
          method: 'POST',
          signal: c.signal,
          headers: {
            Authorization: `RiskFlowKey ${this.options.keyId}:${this.options.clientSecret}`,
            'Content-Type': 'application/json',
            'X-Request-Id': crypto.randomUUID(),
          },
          body: JSON.stringify(body),
        }),
        out = await r.json();
      if (!r.ok) throw new Error(`RiskFlow ${r.status}: ${JSON.stringify(out)}`);
      return out;
    } finally {
      clearTimeout(timer);
    }
  }
}

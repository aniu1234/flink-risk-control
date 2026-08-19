package riskflow

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"strings"
	"time"
)

type Client struct {
	baseURL, authorization string
	http                   *http.Client
}
type Event struct {
	EventID       string         `json:"eventId,omitempty"`
	SubjectType   string         `json:"subjectType,omitempty"`
	SubjectID     string         `json:"subjectId"`
	EventType     string         `json:"eventType"`
	SchemaVersion string         `json:"schemaVersion,omitempty"`
	OccurredAt    int64          `json:"occurredAt,omitempty"`
	Payload       map[string]any `json:"payload"`
}

func NewClient(url, id, secret string) *Client {
	return &Client{strings.TrimRight(url, "/"), "RiskFlowKey " + id + ":" + secret, &http.Client{Timeout: 3 * time.Second}}
}
func (c *Client) Ingest(ctx context.Context, e Event) (map[string]any, error) {
	if e.SchemaVersion == "" {
		e.SchemaVersion = "v1"
	}
	if e.OccurredAt == 0 {
		e.OccurredAt = time.Now().UnixMilli()
	}
	return c.post(ctx, "/openapi/v1/events/ingest", e)
}
func (c *Client) post(ctx context.Context, path string, body any) (map[string]any, error) {
	raw, err := json.Marshal(body)
	if err != nil {
		return nil, err
	}
	req, err := http.NewRequestWithContext(ctx, "POST", c.baseURL+path, bytes.NewReader(raw))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Authorization", c.authorization)
	req.Header.Set("Content-Type", "application/json")
	res, err := c.http.Do(req)
	if err != nil {
		return nil, err
	}
	defer res.Body.Close()
	var out map[string]any
	if err = json.NewDecoder(res.Body).Decode(&out); err != nil {
		return nil, err
	}
	if res.StatusCode < 200 || res.StatusCode >= 300 {
		return nil, fmt.Errorf("riskflow status %d: %v", res.StatusCode, out)
	}
	return out, nil
}

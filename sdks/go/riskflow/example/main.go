package main

import (
	"context"
	"fmt"
	riskflow "github.com/qinyadan/riskflow-go"
)

func main() {
	c := riskflow.NewClient("http://localhost:8081", "key-id", "client-secret")
	v, e := c.Ingest(context.Background(), riskflow.Event{EventType: "LOGIN", SubjectID: "user-1001", Payload: map[string]any{"success": false}})
	fmt.Println(v, e)
}

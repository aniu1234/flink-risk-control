import { RiskFlowClient } from '../src/index.js';
const client = new RiskFlowClient({ baseUrl: 'http://localhost:8081', keyId: 'key-id', clientSecret: 'client-secret' });
console.log(await client.events.ingest({ eventType: 'LOGIN', subjectId: 'user-1001', payload: { success: false } }));

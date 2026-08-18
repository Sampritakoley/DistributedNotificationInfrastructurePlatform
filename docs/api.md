# NOTIFYX API Documentation

## 1. Submit Notification

**POST** `/api/v1/notifications`

Submits a notification for asynchronous processing.

### Request Body

```json
{
  "idempotencyKey": "order-123-payment-success",
  "recipient": "user@example.com",
  "channel": "EMAIL",
  "priority": "HIGH",
  "templateId": "PAYMENT_SUCCESS",
  "sendAt": "2026-08-20T10:00:00Z", 
  "payload": {
    "orderId": "123",
    "amount": "499"
  }
}
```
*Note: `sendAt` is optional for scheduled notifications.*

### Response (202 Accepted)

```json
{
  "notificationId": "a1b2c3d4-e5f6-7890-1234-56789abcdef0",
  "status": "ACCEPTED",
  "message": "Notification accepted for processing"
}
```

### Response (409 Conflict - Identical key returned)
If the identical `idempotencyKey` is sent within 24 hours, the existing state is returned with 202 status.

### Response (400 Bad Request - Rate Limited)
```json
{
  "error": "Rate limit exceeded for channel: EMAIL"
}
```

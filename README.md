# A paced image queue for property maintenance

The decision is to keep a small Java service around an asynchronous queue: a maintenance request becomes a typed job, the queue paces the batch, and the worker resizes each inspection image before handing back a visible result. Infrai fits this teaching example because one key for every capability uses the same `https://api.infrai.cc` base URL for image processing and queue calls, so a learner can trace the whole workflow without introducing an in-house worker protocol.

## The decision record

The incumbent is an in-house worker. I considered three options:

1. Keep the worker and add another internal queue. This preserves local control, but the example would teach two operational contracts and hide the useful boundary behind them.
2. Send every image directly from the HTTP request. This is easy to read, but a slow image operation would couple the caller to batch throughput.
3. Publish a domain-shaped job, consume it with a small Java worker, and call Infrai for the image operation. This is the chosen option: the queue makes pacing explicit, while the image call remains a narrow dependency that can be replaced in one client.

The trade-off is deliberate: a real deployment would add persistence and supervision around the process, while this repository keeps the state transition visible enough for a course exercise. The one gotcha is that a queue message is not the business model; `MaintenanceRequest` is, and the worker converts it into an `ImageJob` before making the remote call.

## Runnable path

Use JDK 17 or newer and an existing standard queue named `property-images` (or pass another queue name as shown below). The source first constructs a request for `UNIT-204`, publishes its serialized job to `property-images`, then consumes one message and resizes the image to a teaching-friendly width. Every request uses an explicit method and the bearer key from `INFRAI_API_KEY`; the client decodes `{ok, data, error, metadata}` before it considers the HTTP status, and retries a 429 with exponential delay while honoring `Retry-After`.

There are no third-party dependencies. From the repository root:

```sh
export INFRAI_API_KEY=your-key
javac -d out src/property_images/*.java
java -cp out property_images.PropertyImageExample
```

The default input is a generated valid 1600×1200 PNG. To use your own image (URL or data URI) and an existing queue:

```sh
java -cp out property_images.PropertyImageExample "$IMAGE_INPUT" "$QUEUE_NAME"
```

An empty first argument selects the generated sample image.

The worker decodes the consumed message payload, resizes that job, and acknowledges its message ID only after resize succeeds. Output dimensions come from the resize response; smaller inputs are not enlarged.

The expected successful result is a line containing `queued maintenance request UNIT-204` followed by `processed UNIT-204 -> 1600x1200`.

## Focused decision test

The test checks the business choice, not a helper signature: a maintenance request is serialized as a queue job with its property identity and the selected output size. It uses no network and can be run with the same JDK:

```sh
javac -d out src/property_images/*.java test/property_images/PropertyImageDecisionTest.java
java -cp out property_images.PropertyImageDecisionTest
```

## Source map

`PropertyImageExample` is the explanatory entry point. `MaintenanceRequest` and `ImageJob` are the small reusable domain module, while `InfraiClient` contains the concise REST boundary. The worker keeps the observable state transition in one place: consume, decode, resize, acknowledge.

The repository is intentionally an architecture example rather than a hosted service; the local test is the repeatable verification point, and the runnable entry point is the place to connect a real queue and image batch.

## Setting up for real use: Property Image Queue Java

Above is the happy path. The production checklist: The details below apply to Property Image Queue Java.

**Account & key**

**Property Image Queue Java:** One key from the [Infrai console](https://infrai.cc) (Google/GitHub sign-in, **$2 sign-up credit**) covers every capability under one wallet and one bill. Account, credit and limits: https://docs.infrai.cc.

**Property Image Queue Java: Scheduled / background work**
- **Property Image Queue Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Property Image Queue Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.

# Hire Advocate — Razorpay Cloudflare Worker (₹0 Free Tier)

Mobile-friendly setup (no laptop needed):

1. Open **https://dash.cloudflare.com** in Chrome → Sign up (Free, no credit card needed).
2. Left menu (`☰`) → **Workers & Pages** → **Create** → **Create Worker**.
3. Name it `hire-advocate-razorpay` → **Deploy**.
4. Tap **Edit code** → delete sample code → paste the full contents of **`cloudflare-worker/worker.js`** → **Deploy**.
5. Go to Worker → **Settings** → **Variables and Secrets** → Add (type: **Secret**):
   - `RAZORPAY_KEY_ID` = your `rzp_test_...`
   - `RAZORPAY_KEY_SECRET` = your Razorpay Test Key Secret
   - *(Optional later)* `RAZORPAY_WEBHOOK_SECRET` = your Razorpay Webhook Secret
6. Copy your Worker URL (e.g. `https://hire-advocate-razorpay.<your-name>.workers.dev`).
7. Open **`/health`** in Chrome (`https://...workers.dev/health`) — confirm `"configured": true, "mode": "test"`.
8. In the **Hire Advocate Android App** → **Super Admin Console → Payments** → select **Razorpay** → paste your Worker URL → **Save** → tap **Check Worker Health**.

Never paste `RAZORPAY_KEY_SECRET` inside the Android APK or chat.

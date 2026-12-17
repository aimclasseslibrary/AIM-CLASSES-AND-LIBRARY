import express, { Request, Response } from "express";
import cors from "cors";
import helmet from "helmet";
import { env } from "./config/env";
import paymentsRouter from "./routes/payments";
import liveRouter from "./routes/live";
import videosRouter from "./routes/videos";
import authRouter from "./routes/auth";
import notificationsRouter from "./routes/notifications";
import adminRouter from "./routes/admin";

const app = express();

app.use(helmet());
app.use(
  cors({
    origin: (origin, callback) => {
      if (!origin || env.allowedOrigins.length === 0 || env.allowedOrigins.includes(origin)) {
        return callback(null, true);
      }
      return callback(new Error("CORS origin denied"));
    },
    credentials: true,
  })
);

app.use(
  express.json({
    limit: "1mb",
    verify: (req: Request & { rawBody?: Buffer }, _res, buf) => {
      req.rawBody = buf;
    },
  })
);

app.get("/health", (_req: Request, res: Response) => {
  res.json({ ok: true, service: "aim-classes-library-backend", mode: env.appMode });
});

app.use("/api/v1/payments/razorpay", paymentsRouter);
app.use("/api/payments/razorpay", paymentsRouter);
app.use("/api/v1/live", liveRouter);
app.use("/api/v1/videos", videosRouter);
app.use("/api/v1/auth", authRouter);
app.use("/api/v1/notifications", notificationsRouter);
app.use("/api/v1/admin", adminRouter);

app.listen(env.port, () => {
  console.log(`AIM CLASSES AND LIBRARY backend listening on port ${env.port} (${env.appMode} mode)`);
});

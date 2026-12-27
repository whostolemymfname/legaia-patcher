package com.mistfall.legaia;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** Transport for the rcheevos request callback. Never expose this to JavaScript. */
final class RetroHttp {
    interface Reply { void accept(int status, byte[] body); }

    private static final String ENDPOINT = "https://retroachievements.org/dorequest.php";
    private static final int MAX_RESPONSE = 4 * 1024 * 1024;
    private static final byte[] EMPTY = new byte[0];
    private static final ThreadPoolExecutor NETWORK = new ThreadPoolExecutor(2, 2, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(16));
    private static final ScheduledThreadPoolExecutor TIMER = new ScheduledThreadPoolExecutor(1);
    static {
        NETWORK.allowCoreThreadTimeOut(true);
        TIMER.setRemoveOnCancelPolicy(true);
    }

    /** Takes ownership of the URL-encoded form. Complete every native request exactly once. */
    static void request(String url, byte[] post, String agent, Reply reply) {
        if (!ENDPOINT.equals(url) || post == null || post.length == 0 || post.length > 65536 ||
                agent == null || !agent.matches("[ -~]{1,512}")) {
            if (post != null) Arrays.fill(post, (byte)0);
            reply.accept(-1, EMPTY);
            return;
        }
        Job job = new Job(post, agent, reply);
        // Includes time in the queue, DNS lookup and the request upload, which
        // are not covered reliably by the socket's connect and read timeouts.
        job.deadline = TIMER.schedule(new Runnable() {
            @Override public void run() {
                job.complete(-1, EMPTY);
                NETWORK.remove(job);
            }
        }, 25, TimeUnit.SECONDS);
        try { NETWORK.execute(job); }
        catch (RejectedExecutionException e) { job.complete(-1, EMPTY); }
    }

    private static final class Job implements Runnable {
        private byte[] post;
        final int postLength;
        final String agent;
        final Reply reply;
        final AtomicBoolean finished = new AtomicBoolean();
        volatile Future<?> deadline;

        Job(byte[] post, String agent, Reply reply) {
            this.post = post;
            this.postLength = post.length;
            this.agent = agent;
            this.reply = reply;
        }

        // Either the uploader or an early failure takes ownership and wipes the form.
        private synchronized byte[] takeForm() {
            byte[] data = post;
            post = null;
            return data;
        }

        void complete(int status, byte[] body) {
            if (!finished.compareAndSet(false, true)) return;
            Future<?> timeout = deadline;
            if (timeout != null) timeout.cancel(false);
            byte[] pending = takeForm();
            if (pending != null) Arrays.fill(pending, (byte)0);
            reply.accept(status, body);
        }

        @Override public void run() {
            if (finished.get()) return;
            HttpsURLConnection connection = null;
            int status = -1;
            byte[] body = EMPTY;
            try {
                connection = (HttpsURLConnection)new URL(ENDPOINT).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setUseCaches(false);
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(10000);
                connection.setRequestMethod("POST");
                connection.setRequestProperty("User-Agent", agent);
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(postLength);
                try (OutputStream out = connection.getOutputStream()) {
                    byte[] data = takeForm();
                    if (data == null) return;
                    try { if (!finished.get()) out.write(data); }
                    finally { Arrays.fill(data, (byte)0); }
                }
                if (finished.get()) return;
                int code = connection.getResponseCode();
                if (code < 200 || (code >= 300 && code < 400) ||
                        connection.getContentLengthLong() > MAX_RESPONSE) return;
                try (InputStream in = code >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
                    if (in != null) {
                        ByteArrayOutputStream data = new ByteArrayOutputStream();
                        byte[] block = new byte[8192];
                        for (int n; (n = in.read(block)) != -1;) {
                            if (finished.get() || n > MAX_RESPONSE - data.size()) return;
                            data.write(block, 0, n);
                        }
                        body = data.toByteArray();
                    }
                }
                status = code;
            } catch (IOException | RuntimeException ignored) {
                body = EMPTY;
            } finally {
                try { if (connection != null) connection.disconnect(); }
                catch (RuntimeException ignored) { }
                complete(status, body);
            }
        }
    }
}

// Start exactly the JVM we test. The demo on port 18442 can remain open.
import { spawn } from 'node:child_process';
import { createInterface } from 'node:readline';
import { join } from 'node:path';

export async function startRunner() {
  const java = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
  const child = spawn(
    java,
    [
      '-Xmx160m',
      '-Djava.awt.headless=true',
      '-cp',
      '.runtime/lib/*',
      'app.saakshi.laptop.RunnerKt',
      '--verify',
    ],
    { cwd: new URL('.', import.meta.url), stdio: ['ignore', 'pipe', 'inherit'], windowsHide: true },
  );
  const lines = createInterface({ input: child.stdout });
  const closed = new Promise((resolve) => child.once('close', resolve));
  const kill = () => {
    if (child.exitCode === null && !child.killed) child.kill();
  };
  process.once('exit', kill);
  async function stop() {
    kill();
    await closed;
    process.off('exit', kill);
  }
  let timeout;
  try {
    const base = await new Promise((resolve, reject) => {
      timeout = setTimeout(() => reject(new Error('Runner did not start in 20 seconds')), 20000);
      child.once('error', reject);
      child.once('exit', (code) => reject(new Error('Runner exited before startup, code ' + code)));
      lines.on('line', (line) => {
        const ready = /^Saakshi practice running at (http:\/\/127\.0\.0\.1:\d+\/)$/.exec(line);
        if (ready) resolve(ready[1]);
      });
    });
    return { base, stop };
  } catch (error) {
    await stop();
    throw error;
  } finally {
    clearTimeout(timeout);
    lines.close();
  }
}

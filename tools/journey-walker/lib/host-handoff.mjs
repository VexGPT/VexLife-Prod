import crypto from 'node:crypto';
import fs from 'node:fs';
import { spawnSync } from 'node:child_process';

function sha256File(filePath) {
  return crypto
    .createHash('sha256')
    .update(fs.readFileSync(filePath))
    .digest('hex');
}

export const VEX_RELAY_CONTRACT_REF = 'source.vexrelay.current-contract/v1';

/**
 * Bind one already-formed RETURN to the exact bytes the host will hand back.
 *
 * This is a Journey-Walker-local consumer of the accepted VexRelay/VexLocalBridge human boundary.
 * It does not own VexRelay formation, task semantics, or result consumption.
 */
export function validateReturnArtifact({ returnPath, expectedSha256 = null }) {
  const path = String(returnPath ?? '').trim();
  if (!path) throw new Error('RETURN_PATH_REQUIRED');
  if (!fs.existsSync(path)) throw new Error(`RETURN_PATH_MISSING:${path}`);
  if (!fs.statSync(path).isFile()) throw new Error(`RETURN_PATH_NOT_FILE:${path}`);

  const observedSha256 = sha256File(path);
  if (expectedSha256 !== null) {
    const expected = String(expectedSha256).trim().toLowerCase();
    if (!/^[0-9a-f]{64}$/.test(expected)) {
      throw new Error(`RETURN_SHA256_INVALID:${expectedSha256}`);
    }
    if (observedSha256 !== expected) {
      throw new Error(
        `RETURN_SHA256_MISMATCH:expected=${expected}:observed=${observedSha256}`,
      );
    }
  }

  return {
    path,
    sha256: observedSha256,
  };
}

/**
 * Finder reveal is presentation only. Once a valid RETURN exists, reveal failure must never
 * authorize replay or invalidate the result.
 */
export function revealReturnInFinder(
  returnPath,
  {
    platform = process.platform,
    spawn = spawnSync,
  } = {},
) {
  if (platform !== 'darwin') {
    return {
      state: 'NOT_APPLICABLE',
      attempted: false,
      reason: `PLATFORM_${platform}`,
    };
  }

  const result = spawn(
    '/usr/bin/open',
    ['-R', returnPath],
    {
      encoding: 'utf8',
    },
  );

  if (result.error) {
    return {
      state: 'FAILED',
      attempted: true,
      reason: result.error.message,
    };
  }

  if (result.status !== 0) {
    return {
      state: 'FAILED',
      attempted: true,
      reason: `OPEN_EXIT_${result.status}`,
      stdout: result.stdout || '',
      stderr: result.stderr || '',
    };
  }

  return {
    state: 'REVEALED',
    attempted: true,
    reason: null,
  };
}

/**
 * Human boundary for every terminal carrier path: PASS, HELD, or failure-with-valid-result.
 *
 * Order is deliberate:
 * 1. validate the canonical RETURN bytes;
 * 2. attempt human presentation;
 * 3. print the exact path/digest regardless of presentation success.
 *
 * RETURN validity therefore never depends on Finder.
 */
export function surfaceReturnArtifact({
  returnPath,
  expectedSha256 = null,
  label = 'VEXLIFE_JOURNEY_WALKER_RETURN',
  platform = process.platform,
  spawn = spawnSync,
  output = process.stdout,
}) {
  const artifact =
    validateReturnArtifact({
      returnPath,
      expectedSha256,
    });
  const reveal =
    revealReturnInFinder(
      artifact.path,
      {
        platform,
        spawn,
      },
    );

  output.write(`${label}\t${artifact.path}\n`);
  output.write(`${label}_SHA256\t${artifact.sha256}\n`);
  output.write(`${label}_SURFACE_STATE\t${reveal.state}\n`);

  if (reveal.state === 'FAILED') {
    output.write(
      `${label}_SURFACE_NOTE\tRETURN_VALID_DO_NOT_REPLAY\n`,
    );
  }

  return {
    ...artifact,
    reveal,
  };
}

// [VXG RealForever]

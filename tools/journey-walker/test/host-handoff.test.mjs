import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import {
  revealReturnInFinder,
  surfaceReturnArtifact,
  validateReturnArtifact,
} from '../lib/host-handoff.mjs';
function sha256File(filePath) {
  return crypto
    .createHash('sha256')
    .update(fs.readFileSync(filePath))
    .digest('hex');
}

function fixture() {
  const root =
    fs.mkdtempSync(
      path.join(
        os.tmpdir(),
        'vexlife-host-handoff.',
      ),
    );
  const file =
    path.join(
      root,
      'RETURN-example.zip',
    );
  fs.writeFileSync(
    file,
    Buffer.from('return-bytes'),
  );
  return {
    root,
    file,
    sha256: sha256File(file),
  };
}

test('validateReturnArtifact binds exact existing bytes', () => {
  const value = fixture();
  try {
    assert.deepEqual(
      validateReturnArtifact({
        returnPath: value.file,
        expectedSha256: value.sha256,
      }),
      {
        path: value.file,
        sha256: value.sha256,
      },
    );
  } finally {
    fs.rmSync(
      value.root,
      {
        recursive: true,
        force: true,
      },
    );
  }
});

test('validateReturnArtifact rejects digest drift', () => {
  const value = fixture();
  try {
    assert.throws(
      () =>
        validateReturnArtifact({
          returnPath: value.file,
          expectedSha256: '0'.repeat(64),
        }),
      /RETURN_SHA256_MISMATCH/,
    );
  } finally {
    fs.rmSync(
      value.root,
      {
        recursive: true,
        force: true,
      },
    );
  }
});

test('Finder reveal success reports presentation without changing RETURN identity', () => {
  const value = fixture();
  const writes = [];
  try {
    const result =
      surfaceReturnArtifact({
        returnPath: value.file,
        expectedSha256: value.sha256,
        platform: 'darwin',
        spawn: () => ({
          status: 0,
          stdout: '',
          stderr: '',
        }),
        output: {
          write: (text) => writes.push(text),
        },
      });

    assert.equal(
      result.sha256,
      value.sha256,
    );
    assert.equal(
      result.reveal.state,
      'REVEALED',
    );
    assert.match(
      writes.join(''),
      /_SURFACE_STATE\tREVEALED/,
    );
  } finally {
    fs.rmSync(
      value.root,
      {
        recursive: true,
        force: true,
      },
    );
  }
});

test('Finder reveal failure retains a valid RETURN and explicitly forbids replay', () => {
  const value = fixture();
  const writes = [];
  try {
    const result =
      surfaceReturnArtifact({
        returnPath: value.file,
        expectedSha256: value.sha256,
        platform: 'darwin',
        spawn: () => ({
          status: 1,
          stdout: '',
          stderr: 'Finder unavailable',
        }),
        output: {
          write: (text) => writes.push(text),
        },
      });

    assert.equal(
      result.sha256,
      value.sha256,
    );
    assert.equal(
      result.reveal.state,
      'FAILED',
    );
    assert.match(
      writes.join(''),
      /RETURN_VALID_DO_NOT_REPLAY/,
    );
  } finally {
    fs.rmSync(
      value.root,
      {
        recursive: true,
        force: true,
      },
    );
  }
});

test('non-macOS handoff retains the exact RETURN without pretending Finder exists', () => {
  const value = fixture();
  try {
    assert.deepEqual(
      revealReturnInFinder(
        value.file,
        {
          platform: 'linux',
        },
      ),
      {
        state: 'NOT_APPLICABLE',
        attempted: false,
        reason: 'PLATFORM_linux',
      },
    );
  } finally {
    fs.rmSync(
      value.root,
      {
        recursive: true,
        force: true,
      },
    );
  }
});

// [VXG RealForever]

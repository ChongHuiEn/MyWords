class WavRecorder extends AudioWorkletProcessor {
  constructor() {
    super();
    this.frames = new Int16Array(90 * sampleRate);
    this.count = 0;
    this.finished = false;
    this.port.onmessage = () => this.finish();
  }

  process(inputs) {
    if (this.finished) return false;
    const input = inputs[0][0];
    if (!input) return true;
    const length = Math.min(input.length, this.frames.length - this.count);
    for (let i = 0; i < length; i++) {
      const sample = Math.max(-1, Math.min(1, input[i]));
      this.frames[this.count++] = Math.round(sample * (sample < 0 ? 32768 : 32767));
    }
    if (this.count === this.frames.length) this.finish();
    return !this.finished;
  }

  finish() {
    if (this.finished) return;
    this.finished = true;
    const wav = new ArrayBuffer(44 + this.count * 2);
    const bytes = new DataView(wav);
    bytes.setUint32(0, 0x52494646); // RIFF
    bytes.setUint32(4, wav.byteLength - 8, true);
    bytes.setUint32(8, 0x57415645); // WAVE
    bytes.setUint32(12, 0x666d7420); // fmt
    bytes.setUint32(16, 16, true);
    bytes.setUint16(20, 1, true);
    bytes.setUint16(22, 1, true);
    bytes.setUint32(24, sampleRate, true);
    bytes.setUint32(28, sampleRate * 2, true);
    bytes.setUint16(32, 2, true);
    bytes.setUint16(34, 16, true);
    bytes.setUint32(36, 0x64617461); // data
    bytes.setUint32(40, this.count * 2, true);
    for (let i = 0; i < this.count; i++) bytes.setInt16(44 + i * 2, this.frames[i], true);
    this.port.postMessage(wav, [wav]);
    this.frames = null;
  }
}

registerProcessor('wav-recorder', WavRecorder);

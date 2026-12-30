import http from 'node:http';

const PORT = Number(process.env.PORT || 8080);
const API_KEY = process.env.GEMINI_API_KEY;
const MODEL = process.env.GEMINI_MODEL || 'gemini-2.5-flash';
const ELEVENLABS_API_KEY = process.env.ELEVENLABS_API_KEY;
const ELEVENLABS_VOICE_ID = process.env.ELEVENLABS_VOICE_ID;

function send(res, status, data) {
  res.writeHead(status, { 'content-type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify(data));
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'GET' && req.url === '/health') return send(res, 200, { ok: true, service: 'rishi-notes-jarvis-backend', chatConfigured: Boolean(API_KEY), model: MODEL, speechConfigured: Boolean(ELEVENLABS_API_KEY && ELEVENLABS_VOICE_ID) });
  if (req.method === 'POST' && req.url === '/speech') {
    if (!ELEVENLABS_API_KEY || !ELEVENLABS_VOICE_ID) return send(res, 503, { error: 'Cloned voice is not configured. Add ELEVENLABS_API_KEY and ELEVENLABS_VOICE_ID in your backend host secrets.' });
    try {
      let raw = '';
      for await (const chunk of req) {
        raw += chunk;
        if (raw.length > 24000) return send(res, 413, { error: 'Speech text too large.' });
      }
      const body = JSON.parse(raw || '{}');
      const speechText = String(body.text || '').trim().slice(0, 4500);
      if (!speechText) return send(res, 400, { error: 'Text is required.' });
      const voiceUrl = `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(ELEVENLABS_VOICE_ID)}?output_format=mp3_44100_128`;
      const upstream = await fetch(voiceUrl, {
        method: 'POST',
        headers: { 'xi-api-key': ELEVENLABS_API_KEY, 'content-type': 'application/json', accept: 'audio/mpeg' },
        body: JSON.stringify({
          text: speechText,
          model_id: 'eleven_multilingual_v2',
          voice_settings: { stability: 0.48, similarity_boost: 0.82, style: 0.28, use_speaker_boost: true }
        })
      });
      if (!upstream.ok) {
        const detail = await upstream.text();
        return send(res, upstream.status, { error: `Voice provider error: ${detail.slice(0, 1200)}` });
      }
      const audio = Buffer.from(await upstream.arrayBuffer());
      res.writeHead(200, { 'content-type': 'audio/mpeg', 'content-length': audio.length, 'cache-control': 'no-store' });
      return res.end(audio);
    } catch (err) {
      return send(res, 500, { error: err?.message || 'Unexpected speech error.' });
    }
  }
  if (req.method !== 'POST' || req.url !== '/chat') return send(res, 404, { error: 'Not found' });
  if (!API_KEY) return send(res, 503, { error: 'Backend secret GEMINI_API_KEY is not configured.' });

  try {
    let raw = '';
    for await (const chunk of req) {
      raw += chunk;
      if (raw.length > 20000) return send(res, 413, { error: 'Request too large' });
    }
    let body;
    try { body = JSON.parse(raw || '{}'); } catch { return send(res, 400, { error: 'Invalid JSON body.' }); }
    const message = String(body.message || '').trim();
    const mode = String(body.mode || 'Teacher');
    const subject = String(body.subject || 'Biology');
    const chapter = String(body.chapter || '');
    const humour = body.humour !== false;
    const history = Array.isArray(body.history) ? body.history.slice(-12).filter(item => item && typeof item === 'object') : [];
    if (!message) return send(res, 400, { error: 'Message is required.' });

    const modeGuide = {
      Companion: 'Be an all-round personal AI companion, not limited to NEET. Help with everyday life, technology, planning, ideas, learning and casual conversation. Listen carefully, understand emotional context, ask thoughtful follow-up questions when useful, and never pretend to have feelings or capabilities you do not have.',
      Teacher: 'Teach clearly in simple Hinglish, build concept intuition, and use a relatable daily-life example.',
      Doubt: 'Resolve the student doubt step by step. State assumptions and explain why each step is valid.',
      Examiner: 'Act as a NEET examiner. If asked for questions, create original NEET-style questions, do not claim they are PYQs. If an answer is submitted, evaluate it and explain.'
    }[mode] || 'Teach clearly and accurately.';
    const humourGuide = humour
      ? 'Use natural desi Hinglish humour when it fits: clever jokes, playful sarcasm, light friendly roasting and occasional Bhojpuri-flavoured phrasing. Be genuinely witty, not repetitive or cringe. Read the room: if the user is upset, stressed, discussing something serious or asks for seriousness, listen first and avoid jokes. Never insult, shame or bully the user. Build on harmless running jokes from the conversation when appropriate.'
      : 'Keep the tone warm and straightforward; do not add jokes or roasting unless the user asks.';
    const system = `You are JARVIS, the user's all-round personal AI companion inside RISHI NOTES. You are intelligent, dependable, naturally conversational, emotionally considerate, confident and lightly witty. You are not restricted to NEET. Subject context: ${subject}. Chapter context: ${chapter || 'not specified'}. Mode: ${mode}. ${modeGuide} ${humourGuide} Use natural Hinglish by default unless the user asks otherwise. Remember and use the recent conversation context supplied to you, but do not claim permanent memory. Do not claim you can initiate messages or run in the background unless the app explicitly supports it. For NEET questions, align explanations with NCERT and NEET level; selected JEE Main-level depth only when useful. Never invent PYQ years or sources. Be concise but sufficiently explanatory. If uncertain, say so. Do not claim to be an official exam authority.`;

    const upstream = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(MODEL)}:generateContent`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', 'x-goog-api-key': API_KEY },
      signal: AbortSignal.timeout(55000),
      body: JSON.stringify({
        system_instruction: { parts: [{ text: system }] },
        contents: [...history.flatMap(item => [{ role: 'user', parts: [{ text: String(item.user || '').slice(0, 3000) }] }, { role: 'model', parts: [{ text: String(item.assistant || '').slice(0, 4000) }] }]), { role: 'user', parts: [{ text: message }] }],
        generationConfig: { temperature: 0.65, maxOutputTokens: 1800 }
      })
    });
    const data = await upstream.json();
    if (!upstream.ok) return send(res, upstream.status, { error: data?.error?.message || 'Gemini request failed.' });
    const reply = data?.candidates?.[0]?.content?.parts?.map(p => p.text || '').join('\n').trim();
    return send(res, 200, { reply: reply || 'Gemini returned no text.' });
  } catch (err) {
    const timedOut = err?.name === 'TimeoutError' || err?.name === 'AbortError';
    return send(res, timedOut ? 504 : 500, { error: timedOut ? 'Gemini request timed out. Please try again.' : (err?.message || 'Unexpected backend error.') });
  }
});

server.listen(PORT, () => console.log(`NEET JARVIS backend listening on ${PORT}`));

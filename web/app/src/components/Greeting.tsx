import { useState } from 'react';

const KEY = 'nuta-name';

function readName(): string {
  try {
    return localStorage.getItem(KEY) ?? '';
  } catch {
    return '';
  }
}

function greetingFor(date: Date): string {
  const h = date.getHours();
  if (h >= 5 && h < 12) return 'Good morning';
  if (h >= 12 && h < 18) return 'Good afternoon';
  return 'Good evening';
}

/** Home title: "Good evening, Name". The first time, asks for the name and keeps it on this device. */
export function Greeting() {
  const [name, setName] = useState(readName);
  const [draft, setDraft] = useState('');

  if (name) {
    return (
      <div className="mx-(--body-gutter) pt-9">
        <h1 className="type-header-emphasized">
          {greetingFor(new Date())}, {name}
        </h1>
        <button
          className="mt-1.5 type-callout text-secondary underline-offset-2 hover:underline"
          onClick={() => {
            try {
              localStorage.removeItem(KEY);
            } catch {
              /* ignore */
            }
            setName('');
          }}
        >
          Not you?
        </button>
      </div>
    );
  }
  return (
    <form
      className="mx-(--body-gutter) pt-9"
      onSubmit={(e) => {
        e.preventDefault();
        const v = draft.trim().slice(0, 30);
        if (!v) return;
        try {
          localStorage.setItem(KEY, v);
        } catch {
          /* ignore */
        }
        setName(v);
      }}
    >
      <h1 className="type-header-emphasized">Welcome to Nuta</h1>
      <p className="mt-1 text-secondary">What should we call you?</p>
      <div className="mt-3 flex gap-2">
        <input
          autoFocus
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder="Your name"
          maxLength={30}
          className="h-10 w-64 rounded-lg border border-(--searchBarBorderColor) bg-transparent px-3 outline-none focus:border-(--keyColor)"
        />
        <button type="submit" className="h-10 rounded-lg bg-(--keyColorBG) px-5 font-semibold text-white">
          Continue
        </button>
      </div>
    </form>
  );
}

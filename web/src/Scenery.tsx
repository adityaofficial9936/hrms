export function Landscape() {
  return (
    <svg
      className="scene"
      viewBox="0 0 720 155"
      preserveAspectRatio="none"
      aria-hidden
    >
      <defs>
        <linearGradient id="mist">
          <stop stopColor="#e7f0ff" />
          <stop offset="1" stopColor="#e7f0ff" stopOpacity="0" />
        </linearGradient>
        <path
          id="pine"
          d="M0 0l-5 14 3-1-7 12 5-2-9 15 10-3-1 8h7l-1-8 11 3-9-15 5 2-7-12 3 1Z"
        />
      </defs>
      <circle cx="504" cy="64" r="39" fill="#fff6d6" />
      <path
        fill="#c8defb"
        d="M0 130L130 96 188 108 293 65 340 80 404 50 507 92 557 65 585 70 652 34 720 60V155H0"
      />
      <path
        fill="#a5c7f5"
        d="M0 155V128L158 90 188 98 218 82 261 92 317 78 411 113 448 107 482 116 618 67 652 78 720 45V155"
      />
      <path
        fill="#78a8ea"
        d="M0 155V145Q94 81 196 114T357 120L397 117 445 132 509 119 574 101 627 85 720 94V155"
      />
      <path fill="#deeefe" d="M284 127H601L567 155H351Z" />
      <path
        fill="#a4c8f3"
        d="M409 132h128l-71 2zm-10 9h63l-22 2zm74 6h53l-12 2z"
      />
      {[0, 1].map((k) => (
        <g key={k} fill={k ? "#1e407b" : "#426cb2"}>
          <path
            d={
              k
                ? "M0 155Q171 101 400 155M495 155Q648 128 720 84V155"
                : "M0 155V114Q290 107 427 149L382 155M475 155Q625 82 720 81V155"
            }
          />
          {Array.from({ length: 112 }, (_, i) => {
            let x = i < 65 ? i * 6 : 520 + (i - 65) * 4.5,
              t = x < 400 ? 1 - x / 400 : (x - 520) / 200;
            let h =
              (0.14 + t * (0.45 + Math.sin(i * 31 + k) * 0.25)) *
              (k ? 1.55 : 1);
            return (
              <use
                key={i}
                href="#pine"
                transform={
                  "translate(" +
                  x +
                  " " +
                  ((k ? 160 : 149) - t * (x < 400 ? 26 : 59) - h * 40) +
                  ") scale(" +
                  h +
                  ")"
                }
              />
            );
          })}
        </g>
      ))}
      <g fill="none" stroke="#345984" strokeWidth="1.6" strokeLinecap="round">
        {[
          [337, 40],
          [365, 30],
          [386, 48],
          [559, 37],
        ].map(([x, y]) => (
          <path key={x} d={"M" + x + " " + y + "q5 0 8 4q2-5 8-6"} />
        ))}
      </g>
      <rect width="390" height="155" fill="url(#mist)" />
    </svg>
  );
}

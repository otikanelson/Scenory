document.addEventListener('DOMContentLoaded', () => {
  const navbar = document.getElementById('navbar');
  const showcase = document.getElementById('showcase');

  const deckItems = [
    { el: document.getElementById('item1'), type: 'text' },
    { el: document.getElementById('item2'), type: 'media' },
    { el: document.getElementById('item3'), type: 'text' },
    { el: document.getElementById('item4'), type: 'media' },
    { el: document.getElementById('item5'), type: 'text' },
    { el: document.getElementById('item6'), type: 'media' }
  ];

  const lessMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const play = (video) => video.play().catch(() => { video.controls = true; }); // the browser said no: let people start it

  // The recording in a feature frame starts from the beginning each time its frame arrives.
  const setShown = (el, shown) => {
    const video = el.querySelector('video');
    if (!video || lessMotion || shown === (el.dataset.shown === 'true')) return;
    el.dataset.shown = shown;
    if (shown) {
      video.currentTime = 0;
      play(video);
    } else {
      video.pause();
    }
  };

  const clamp = (val, min = 0, max = 1) => Math.min(Math.max(val, min), max);

  window.addEventListener('scroll', () => {
    const scrollY = window.scrollY;

    if (scrollY > 50) {
      navbar.classList.add('scrolled');
    } else {
      navbar.classList.remove('scrolled');
    }

    if (!showcase) return;

    const showcaseRect = showcase.getBoundingClientRect();
    const showcaseTotalHeight = showcase.offsetHeight - window.innerHeight;
    const progress = clamp(-showcaseRect.top / showcaseTotalHeight);
    const onScreen = showcaseRect.top < window.innerHeight && showcaseRect.bottom > 0;

    // 6 Equal Brackets across 100% progress (~0.166 each)
    // Fast 3% transition in/out, long 10.6% stationary hold phase (1 full scroll step per item)
    const ranges = [
      { inStart: 0.00, holdStart: 0.03, holdEnd: 0.136, outEnd: 0.166 }, // Item 1 (Text 1)
      { inStart: 0.166, holdStart: 0.196, holdEnd: 0.302, outEnd: 0.332 }, // Item 2 (Media 1)
      { inStart: 0.332, holdStart: 0.362, holdEnd: 0.468, outEnd: 0.498 }, // Item 3 (Text 2)
      { inStart: 0.498, holdStart: 0.528, holdEnd: 0.634, outEnd: 0.664 }, // Item 4 (Media 2)
      { inStart: 0.664, holdStart: 0.694, holdEnd: 0.800, outEnd: 0.830 }, // Item 5 (Text 3)
      { inStart: 0.830, holdStart: 0.860, holdEnd: 0.970, outEnd: 1.000 }  // Item 6 (Media 3)
    ];

    deckItems.forEach((item, index) => {
      const r = ranges[index];
      const el = item.el;
      if (!el) return;

      setShown(el, onScreen && progress >= r.inStart && progress <= r.outEnd);

      if (progress < r.inStart || progress > r.outEnd) {
        el.style.opacity = '0';
        el.style.pointerEvents = 'none';
        if (item.type === 'text') {
          el.style.transform = 'translateY(30px) scale(0.96)';
        } else {
          el.style.transform = 'translateX(100%)';
        }
      } else {
        el.style.opacity = '1';
        el.style.pointerEvents = 'auto';

        if (item.type === 'text') {
          if (progress < r.holdStart) {
            // Animate In
            const inPhase = (progress - r.inStart) / (r.holdStart - r.inStart);
            el.style.transform = `translateY(${(30 * (1 - inPhase)).toFixed(1)}px) scale(1)`;
            el.style.opacity = inPhase.toFixed(3);
          } else if (progress >= r.holdStart && progress <= r.holdEnd) {
            // Hold Stationary
            el.style.transform = 'translateY(0px) scale(1)';
            el.style.opacity = '1';
          } else {
            // Animate Out
            const outPhase = (progress - r.holdEnd) / (r.outEnd - r.holdEnd);
            el.style.transform = `translateY(-${(20 * outPhase).toFixed(1)}px) scale(1)`;
            el.style.opacity = (1 - outPhase).toFixed(3);
          }
        } else {
          if (progress < r.holdStart) {
            // Wipe In
            const wipeIn = (progress - r.inStart) / (r.holdStart - r.inStart);
            el.style.transform = `translateX(${(100 * (1 - wipeIn)).toFixed(1)}%)`;
          } else if (progress >= r.holdStart && progress <= r.holdEnd) {
            // Hold Stationary
            el.style.transform = 'translateX(0%)';
          } else {
            // Wipe Out
            if (index === deckItems.length - 1) {
              el.style.transform = 'translateX(0%)';
            } else {
              const wipeOut = (progress - r.holdEnd) / (r.outEnd - r.holdEnd);
              el.style.transform = `translateX(-${(100 * wipeOut).toFixed(1)}%)`;
            }
          }
        }
      }
    });
  });

  // ---------------------------------------------------------------- the recordings

  const demo = document.getElementById('demo');
  const steps = [...document.querySelectorAll('.demo-step')];
  const clips = [...document.querySelectorAll('video[data-clip]')];
  if (lessMotion) {
    clips.forEach((video) => { video.controls = true; });
  } else {
    // The clips on the cards only load and play while they are on the screen.
    const watcher = new IntersectionObserver((entries) => {
      entries.forEach(({ target, isIntersecting }) => {
        if (isIntersecting) {
          play(target);
        } else {
          target.pause();
        }
      });
    }, { threshold: 0.35 });
    clips.filter((video) => !showcase.contains(video)).forEach((video) => watcher.observe(video));

    // The demo starts by itself once, and stays paused if someone pauses it.
    let pausedByPage = true;
    new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting && pausedByPage && !demo.ended) {
        pausedByPage = false;
        play(demo);
      } else if (!entry.isIntersecting && !demo.paused) {
        pausedByPage = true;
        demo.pause();
      }
    }, { threshold: 0.5 }).observe(demo);
  }

  demo.addEventListener('timeupdate', () => {
    const current = steps.filter((step) => demo.currentTime >= Number(step.dataset.time) - 0.05).pop() || steps[0];
    steps.forEach((step) => step.classList.toggle('active', step === current));
  });

  steps.forEach((step) => {
    step.addEventListener('click', () => {
      demo.currentTime = Number(step.dataset.time);
      play(demo);
    });
  });
});

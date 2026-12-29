(function () {
  "use strict";

  var canvas = document.querySelector(".wave-canvas");
  if (!canvas) return;

  var ctx = canvas.getContext("2d");
  var panel = canvas.parentElement;
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)");
  var frame = 0;
  var start = performance.now();
  var width = 0;
  var height = 0;

  function resize() {
    var rect = panel.getBoundingClientRect();
    var dpr = Math.min(window.devicePixelRatio || 1, 2);
    width = rect.width;
    height = rect.height;
    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    canvas.style.width = width + "px";
    canvas.style.height = height + "px";
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    draw(reduced.matches ? 0 : (performance.now() - start) / 1000);
  }

  function drawLine(time, line) {
    var step = Math.max(8, width / 90);
    var base = height * 0.76 + line.offset;
    var amplitude = Math.min(27, height * 0.055);
    ctx.beginPath();

    for (var x = 0; x <= width; x += step) {
      var u = x / width;
      var broad = Math.sin(u * Math.PI * 1.75 + time * 0.105 + line.phase) * amplitude;
      var ripple = Math.sin(u * Math.PI * 3.5 - time * 0.082 + line.phase * 0.7) * amplitude * 0.14;
      var y = base + broad + ripple;
      if (x === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    }

    ctx.lineWidth = 1.25;
    ctx.strokeStyle = line.color;
    ctx.shadowBlur = 8;
    ctx.shadowColor = line.glow;
    ctx.stroke();
    ctx.shadowBlur = 0;
  }

  function draw(time) {
    ctx.clearRect(0, 0, width, height);
    ctx.fillStyle = "#111750";
    ctx.fillRect(0, 0, width, height);

    var spacing = Math.max(5, Math.min(9, height * 0.018));
    var lines = [
      { offset: -spacing * 1.5, phase: -0.045, color: "rgba(185,221,164,0.48)", glow: "rgba(185,221,164,0.38)" },
      { offset: -spacing * 0.5, phase: -0.015, color: "rgba(185,221,164,0.40)", glow: "rgba(185,221,164,0.32)" },
      { offset: spacing * 0.5, phase: 0.015, color: "rgba(244,206,69,0.42)", glow: "rgba(244,206,69,0.34)" },
      { offset: spacing * 1.5, phase: 0.045, color: "rgba(185,221,164,0.48)", glow: "rgba(185,221,164,0.38)" }
    ];
    lines.forEach(function (line) { drawLine(time, line); });
  }

  function animate(now) {
    if (!reduced.matches && !document.hidden) {
      draw((now - start) / 1000);
      frame = requestAnimationFrame(animate);
    }
  }

  function syncAnimation() {
    cancelAnimationFrame(frame);
    if (reduced.matches) draw(0);
    else if (!document.hidden) frame = requestAnimationFrame(animate);
  }

  window.addEventListener("resize", resize);
  document.addEventListener("visibilitychange", syncAnimation);
  if (reduced.addEventListener) reduced.addEventListener("change", syncAnimation);
  resize();
  syncAnimation();
})();

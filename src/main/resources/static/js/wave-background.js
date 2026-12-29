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
    var step = Math.max(6, width / 120);
    var base = height * 0.875 + line.offset;
    var amplitude = Math.min(52, height * 0.055);
    var points = [];

    for (var x = -step; x <= width + step; x += step) {
      var u = x / width;
      var broad = Math.sin(u * Math.PI * 2 - time * 0.105 + line.phase) * amplitude;
      var secondary = Math.sin(u * Math.PI * 4 - time * 0.105 + line.phase * 1.7) * amplitude * 0.1;
      points.push({ x: x, y: base + broad + secondary });
    }

    ctx.beginPath();
    points.forEach(function (point, index) {
      if (index === 0) ctx.moveTo(point.x, point.y);
      else ctx.lineTo(point.x, point.y);
    });
    for (var index = points.length - 1; index >= 0; index--) {
      ctx.lineTo(points[index].x, points[index].y + line.depth);
    }
    ctx.closePath();

    var fill = ctx.createLinearGradient(0, base - amplitude, 0, base + amplitude + line.depth);
    fill.addColorStop(0, line.fillTop);
    fill.addColorStop(0.5, line.fillMid);
    fill.addColorStop(1, line.fillBottom);
    ctx.fillStyle = fill;
    ctx.shadowBlur = 15;
    ctx.shadowColor = line.glow;
    ctx.fill();

    ctx.beginPath();
    points.forEach(function (point, index) {
      if (index === 0) ctx.moveTo(point.x, point.y);
      else ctx.lineTo(point.x, point.y);
    });
    ctx.lineWidth = 1.35;
    ctx.strokeStyle = line.color;
    ctx.stroke();
    ctx.shadowBlur = 0;
  }

  function draw(time) {
    ctx.clearRect(0, 0, width, height);

    var spacing = Math.max(15, Math.min(25, height * 0.027));
    var lines = [
      { offset: -spacing * 0.55, depth: 19, phase: -0.58, color: "rgba(185,221,164,0.58)", glow: "rgba(185,221,164,0.32)", fillTop: "rgba(185,221,164,0.025)", fillMid: "rgba(185,221,164,0.10)", fillBottom: "rgba(185,221,164,0.018)" },
      { offset: spacing * 0.55, depth: 22, phase: 0.47, color: "rgba(244,206,69,0.62)", glow: "rgba(244,206,69,0.3)", fillTop: "rgba(185,221,164,0.015)", fillMid: "rgba(185,221,164,0.075)", fillBottom: "rgba(185,221,164,0.012)" }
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

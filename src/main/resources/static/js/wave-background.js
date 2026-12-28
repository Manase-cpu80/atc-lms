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

  function ribbon(time, base, amp, phase, speed, color, thickness) {
    var step = Math.max(10, width / 70);

    ctx.beginPath();
    for (var x = -step; x <= width + step; x += step) {
      var u = x / width;
      var y = base
        + Math.sin(u * Math.PI * 2.1 + time * speed + phase) * amp
        + Math.sin(u * Math.PI * 5.2 - time * speed * 0.43 + phase * 1.7) * amp * 0.34
        + Math.cos(u * Math.PI * 8.4 + time * speed * 0.21 + phase) * amp * 0.12;
      if (x === -step) ctx.moveTo(x, y); else ctx.lineTo(x, y);
    }
    ctx.lineTo(width + step, base + amp * 2.1);
    ctx.lineTo(-step, base + amp * 2.1);
    ctx.closePath();
    var gradient = ctx.createLinearGradient(0, base - amp * 2, width, base + amp * 2);
    gradient.addColorStop(0, "rgba(185,221,164,0)");
    gradient.addColorStop(0.22, color);
    gradient.addColorStop(0.72, color);
    gradient.addColorStop(1, "rgba(244,206,69,0)");
    ctx.fillStyle = gradient;
    ctx.fill();

    ctx.beginPath();
    for (var lineX = -step; lineX <= width + step; lineX += step) {
      var lineU = lineX / width;
      var lineY = base
        + Math.sin(lineU * Math.PI * 2.1 + time * speed + phase) * amp
        + Math.sin(lineU * Math.PI * 5.2 - time * speed * 0.43 + phase * 1.7) * amp * 0.34
        + Math.cos(lineU * Math.PI * 8.4 + time * speed * 0.21 + phase) * amp * 0.12;
      if (lineX === -step) ctx.moveTo(lineX, lineY); else ctx.lineTo(lineX, lineY);
    }
    ctx.lineWidth = thickness;
    ctx.strokeStyle = color;
    ctx.shadowBlur = thickness * 3;
    ctx.shadowColor = color;
    ctx.stroke();
    ctx.shadowBlur = 0;
  }

  function draw(time) {
    ctx.clearRect(0, 0, width, height);
    ctx.fillStyle = "#111750";
    ctx.fillRect(0, 0, width, height);
    ribbon(time, height * 0.23, height * 0.085, 0.2, 0.16, "rgba(185,221,164,0.18)", 2);
    ribbon(time, height * 0.39, height * 0.105, 1.4, 0.11, "rgba(185,221,164,0.13)", 3);
    ribbon(time, height * 0.54, height * 0.125, 2.8, 0.14, "rgba(244,206,69,0.12)", 2);
    ribbon(time, height * 0.68, height * 0.095, 4.1, 0.09, "rgba(185,221,164,0.20)", 4);
    ribbon(time, height * 0.82, height * 0.13, 5.3, 0.12, "rgba(185,221,164,0.11)", 3);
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

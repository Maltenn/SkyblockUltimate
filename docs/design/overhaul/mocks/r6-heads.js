// Project a skin's head and hat into the same inventory slot.
function drawHead(canvas, skinUrl, size) {
  const pixels = Math.round(size * window.devicePixelRatio);
  canvas.width = canvas.height = pixels;
  canvas.style.width = canvas.style.height = size + 'px';
  const ctx = canvas.getContext('2d');
  ctx.imageSmoothingEnabled = false;
  const skin = new Image();
  skin.onload = () => {
    // Shade the atlas before projection so transparent hat pixels stay transparent.
    const atlas = document.createElement('canvas');
    atlas.width = 64;
    atlas.height = 16;
    const paint = atlas.getContext('2d');
    paint.drawImage(skin, 0, 0);
    paint.globalCompositeOperation = 'source-atop';
    for (const u of [0, 32]) {
      paint.fillStyle = 'rgba(0,0,0,.2)';
      paint.fillRect(u + 8, 8, 8, 8);
      paint.fillStyle = 'rgba(0,0,0,.4)';
      paint.fillRect(u + 16, 8, 8, 8);
    }

    // Each horizontal edge projects to (±x, y) at 45° yaw and 30° pitch.
    const center = pixels / 2;
    const edge = pixels / (1.125 * (Math.SQRT1_2 + Math.cos(Math.PI / 6)));
    function layer(u, scale) {
      const x = edge * scale * Math.SQRT1_2;
      const y = x / 2;
      const h = edge * scale * Math.cos(Math.PI / 6);
      const side = center - h / 2;
      ctx.setTransform(x, y, -x, y, center, side - y);
      ctx.drawImage(atlas, u + 8, 0, 8, 8, 0, 0, 1, 1);
      ctx.setTransform(x, y, 0, h, center - x, side);
      ctx.drawImage(atlas, u + 8, 8, 8, 8, 0, 0, 1, 1);
      ctx.setTransform(x, -y, 0, h, center, side + y);
      ctx.drawImage(atlas, u + 16, 8, 8, 8, 0, 0, 1, 1);
    }
    layer(0, 1);
    layer(32, 1.125);
    ctx.resetTransform();
  };
  skin.src = skinUrl;
}

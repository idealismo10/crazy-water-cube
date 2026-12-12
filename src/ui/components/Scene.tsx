/** 背景氛围：水下光感，克制版 —— 一层顶光、三团柔色（给玻璃折射用）、一道焦散、三颗慢气泡。 */
export function Scene() {
  return (
    <div className="scene" aria-hidden="true">
      <span className="scene__glow" />
      <span className="scene__blob scene__blob--a" />
      <span className="scene__blob scene__blob--b" />
      <span className="scene__blob scene__blob--c" />
      <span className="scene__caustic" />
      <span className="scene__bubble scene__bubble--a" />
      <span className="scene__bubble scene__bubble--b" />
      <span className="scene__bubble scene__bubble--c" />
    </div>
  );
}

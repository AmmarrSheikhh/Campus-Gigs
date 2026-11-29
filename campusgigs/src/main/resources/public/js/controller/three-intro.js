import { animate, stagger, utils } from "animejs";
import * as THREE from "three";
import { getInstances } from "animejs/adapters/three";

const gridSize = 6;
const pieceSize = 0.19;
const spacing = 0.23;
const spread = (gridSize - 1) / 2 * spacing;

export function createIntroCube(container, canvas) {
  if (!container || !canvas) throw new Error("Intro cube canvas is missing.");

  const renderer = new THREE.WebGLRenderer({
    canvas,
    alpha: true,
    antialias: true,
    powerPreference: "low-power"
  });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
  renderer.setClearColor(0x000000, 0);

  const scene = new THREE.Scene();
  const camera = new THREE.PerspectiveCamera(42, 1, 0.1, 30);
  camera.position.z = 4.2;
  scene.add(new THREE.AmbientLight(0xffffff, 1.2));

  const keyLight = new THREE.DirectionalLight(0xffffff, 2.5);
  keyLight.position.set(-2, 4, 5);
  scene.add(keyLight);

  const geometry = new THREE.BoxGeometry(pieceSize, pieceSize, pieceSize);
  const material = new THREE.MeshStandardMaterial({
    color: 0xffffff,
    metalness: 0.12,
    roughness: 0.36,
    transparent: true
  });
  const mesh = new THREE.InstancedMesh(geometry, material, gridSize ** 3);
  mesh.instanceMatrix.setUsage(THREE.DynamicDrawUsage);
  for (let index = 0; index < mesh.count; index += 1) {
    const color = index % 5 === 0 ? "#baff29" : index % 3 === 0 ? "#dfff8a" : "#f6f5ef";
    mesh.setColorAt(index, new THREE.Color(color));
  }
  if (mesh.instanceColor) mesh.instanceColor.needsUpdate = true;
  scene.add(mesh);

  const instances = getInstances(mesh);
  utils.set(instances, {
    x: stagger([-spread, spread], { grid: [gridSize, gridSize, gridSize], axis: "x" }),
    y: stagger([-spread, spread], { grid: [gridSize, gridSize, gridSize], axis: "y" }),
    z: stagger([-spread, spread], { grid: [gridSize, gridSize, gridSize], axis: "z" })
  });

  const animations = [
    animate(mesh, {
      rotateX: { from: -24, to: 372, duration: 5200 },
      rotateY: { from: -32, to: 420, duration: 5200 },
      scale: { from: 0.82, to: 1.04, duration: 5200 },
      ease: "inOutSine"
    })
  ];
  let frame = 0;
  let disposed = false;
  let explosion = null;

  function resize() {
    const { width, height } = container.getBoundingClientRect();
    if (!width || !height || disposed) return;
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
  }

  function render() {
    if (disposed || document.hidden) {
      frame = 0;
      return;
    }
    renderer.render(scene, camera);
    frame = requestAnimationFrame(render);
  }

  function handleVisibilityChange() {
    if (document.hidden) {
      cancelAnimationFrame(frame);
      frame = 0;
    } else if (!disposed && !frame) {
      frame = requestAnimationFrame(render);
    }
  }

  resize();
  container.classList.add("has-three-cube");
  window.addEventListener("resize", resize, { passive: true });
  document.addEventListener("visibilitychange", handleVisibilityChange);
  render();

  return {
    explode() {
      if (explosion) return explosion;
      explosion = new Promise(resolve => {
        animations.push(animate(instances, {
          x: instance => instance.x * 3.2,
          y: instance => instance.y * 3.2,
          z: instance => instance.z * 3.2,
          duration: 1250,
          delay: stagger([0, 240], { grid: true, from: "center", reversed: true, ease: "in(3)" }),
          ease: "out(3)",
          onComplete: resolve
        }));
        animations.push(animate(mesh, {
          rotateX: 132,
          rotateY: 660,
          scale: 0.2,
          opacity: 0,
          duration: 1250,
          ease: "out(3)"
        }));
      });
      return explosion;
    },
    dispose() {
      if (disposed) return;
      disposed = true;
      cancelAnimationFrame(frame);
      window.removeEventListener("resize", resize);
      document.removeEventListener("visibilitychange", handleVisibilityChange);
      animations.forEach(animation => animation.pause());
      container.classList.remove("has-three-cube");
      geometry.dispose();
      material.dispose();
      renderer.dispose();
      renderer.forceContextLoss();
    }
  };
}

import React, { useRef, useEffect, useState, useCallback } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { Voxel, VoxelMaterialProperties, VoxelToolType, ToolSettings } from '../types/sprite';
import { Wand2, X } from 'lucide-react';
import { CameraNavigator3D, ViewPreset } from './CameraNavigator3D';
import {
  DEFAULT_VOXEL_MATERIAL,
  MaterialSettingsPanel,
  normalizeVoxelColorKey
} from './MaterialSettingsPanel';

interface ModelEditor3DProps {
  voxels: Voxel[];
  gridSize: number;
  activeColor: string;
  activeVoxelTool: VoxelToolType;
  onSelectVoxelTool: (tool: VoxelToolType) => void;
  toolSettings: ToolSettings;
  onUpdateToolSettings: (updates: Partial<ToolSettings>) => void;
  onUpdateVoxels: (newVoxels: Voxel[]) => void;
  onColorPick: (color: string) => void;
  onExtrude2D: () => void;
}

const _vec3A = new THREE.Vector3();
const _vec3B = new THREE.Vector3();
const _mat4 = new THREE.Matrix4();
const _color = new THREE.Color();

export const ModelEditor3D: React.FC<ModelEditor3DProps> = ({
  voxels,
  gridSize,
  activeColor,
  activeVoxelTool,
  onSelectVoxelTool,
  toolSettings,
  onUpdateToolSettings,
  onUpdateVoxels,
  onColorPick,
  onExtrude2D
}) => {
  const mountRef = useRef<HTMLDivElement>(null);
  const [boxStart, setBoxStart] = useState<{ x: number; y: number; z: number } | null>(null);
  const [showMaterialPanel, setShowMaterialPanel] = useState<boolean>(false);

  const showGrid = toolSettings.voxelShowGrid !== false;
  const autoRotate = Boolean(toolSettings.voxelAutoRotate);
  const depthPreview = Boolean(toolSettings.voxelDepthPreview);
  const voxelMaterials: Record<string, VoxelMaterialProperties> = toolSettings.voxelMaterials ?? {};
  const sliceY = Math.min(gridSize - 1, Math.max(0, toolSettings.voxelSliceY ?? 0));

  // Clear pending box corner if user leaves box tool
  useEffect(() => {
    if (activeVoxelTool !== 'box' && boxStart) {
      setBoxStart(null);
    }
  }, [activeVoxelTool, boxStart]);

  const threeRef = useRef<{
    scene: THREE.Scene;
    camera: THREE.PerspectiveCamera;
    renderer: THREE.WebGLRenderer;
    controls: OrbitControls;
    instancedMesh: THREE.InstancedMesh | null;
    standardMaterial: THREE.MeshStandardMaterial;
    depthMaterial: THREE.ShaderMaterial;
    shadowPlane: THREE.Mesh;
    gridHelper: THREE.GridHelper | null;
    baseGridHelper: THREE.GridHelper | null;
    ghostMesh: THREE.Mesh;
    boxAnchorMesh: THREE.Mesh;
    boxPreviewMesh: THREE.Mesh;
    symPlaneX: THREE.Mesh;
    symPlaneY: THREE.Mesh;
    symPlaneZ: THREE.Mesh;
    raycaster: THREE.Raycaster;
    mouse: THREE.Vector2;
    plane: THREE.Mesh;
    isSoftwareGl: boolean;
    camTween: {
      pos: THREE.Vector3;
      target: THREE.Vector3;
    } | null;
    requestRender: () => void;
  } | null>(null);

  // Sync props to mutable refs for event handlers
  const voxelsRef = useRef<Voxel[]>(voxels);
  useEffect(() => {
    voxelsRef.current = voxels;
  }, [voxels]);

  const activeColorRef = useRef<string>(activeColor);
  useEffect(() => {
    activeColorRef.current = activeColor;
  }, [activeColor]);

  const activeToolRef = useRef<VoxelToolType>(activeVoxelTool);
  useEffect(() => {
    activeToolRef.current = activeVoxelTool;
  }, [activeVoxelTool]);

  const toolSettingsRef = useRef<ToolSettings>(toolSettings);
  useEffect(() => {
    toolSettingsRef.current = toolSettings;
  }, [toolSettings]);

  const gridSizeRef = useRef<number>(gridSize);
  useEffect(() => {
    gridSizeRef.current = gridSize;
  }, [gridSize]);

  const boxStartRef = useRef<{ x: number; y: number; z: number } | null>(boxStart);
  useEffect(() => {
    boxStartRef.current = boxStart;
  }, [boxStart]);

  const depthPreviewRef = useRef<boolean>(depthPreview);
  useEffect(() => {
    depthPreviewRef.current = depthPreview;
  }, [depthPreview]);

  const voxelMaterialsRef = useRef<Record<string, VoxelMaterialProperties>>(voxelMaterials);
  useEffect(() => {
    voxelMaterialsRef.current = voxelMaterials;
  }, [voxelMaterials]);

  // Mount Three.js scene once
  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    const isSoftwareGl = (() => {
      const gl = document.createElement('canvas').getContext('webgl2');
      if (!gl) return true;
      const ext = gl.getExtension('WEBGL_debug_renderer_info');
      const param = ext ? ext.UNMASKED_RENDERER_WEBGL : gl.RENDERER;
      const gpu = String(gl.getParameter(param));
      gl.getExtension('WEBGL_lose_context')?.loseContext();
      return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
    })();

    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0x090d16);
    scene.fog = new THREE.Fog(0x090d16, 40, 100);

    const w = Math.max(1, container.clientWidth);
    const h = Math.max(1, container.clientHeight);
    const camera = new THREE.PerspectiveCamera(45, w / h, 0.1, 220);
    camera.position.set(22, 18, 26);

    const renderer = new THREE.WebGLRenderer({
      antialias: !isSoftwareGl,
      powerPreference: 'high-performance',
      preserveDrawingBuffer: true
    });
    renderer.setSize(w, h);
    renderer.setPixelRatio(isSoftwareGl ? 1 : Math.min(window.devicePixelRatio, 2));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.12;
    renderer.shadowMap.enabled = !isSoftwareGl;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.domElement.style.touchAction = 'none';
    renderer.domElement.style.display = 'block';

    container.appendChild(renderer.domElement);

    const controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = !isSoftwareGl;
    controls.dampingFactor = 0.08;
    controls.target.set(0, 4, 0);
    controls.maxPolarAngle = Math.PI / 2 + 0.12;
    controls.minDistance = 5;
    controls.maxDistance = 80;
    controls.touches = {
      ONE: THREE.TOUCH.ROTATE,
      TWO: THREE.TOUCH.DOLLY_PAN
    };

    const pmremGenerator = new THREE.PMREMGenerator(renderer);
    scene.environment = pmremGenerator.fromScene(new RoomEnvironment(), 0.04).texture;
    pmremGenerator.dispose();

    // 3-Point Studio Lighting Rig
    const keyLight = new THREE.DirectionalLight(0xfffaed, 2.6);
    keyLight.position.set(16, 32, 20);
    keyLight.castShadow = !isSoftwareGl;
    if (keyLight.castShadow) {
      keyLight.shadow.mapSize.width = 1024;
      keyLight.shadow.mapSize.height = 1024;
      keyLight.shadow.camera.near = 1;
      keyLight.shadow.camera.far = 75;
      keyLight.shadow.bias = -0.0005;
      keyLight.shadow.normalBias = 0.02;
      const d = 22;
      keyLight.shadow.camera.left = -d;
      keyLight.shadow.camera.right = d;
      keyLight.shadow.camera.top = d;
      keyLight.shadow.camera.bottom = -d;
    }
    scene.add(keyLight);

    const fillLight = new THREE.HemisphereLight(0x93c5fd, 0x1e293b, 1.35);
    scene.add(fillLight);

    const rimLight = new THREE.DirectionalLight(0x38bdf8, 1.15);
    rimLight.position.set(-16, 12, -20);
    scene.add(rimLight);

    // Contact Shadow Ground Plane
    const shadowGeo = new THREE.PlaneGeometry(72, 72);
    const shadowMat = new THREE.ShadowMaterial({ opacity: 0.35 });
    const shadowPlane = new THREE.Mesh(shadowGeo, shadowMat);
    shadowPlane.rotation.x = -Math.PI / 2;
    shadowPlane.position.y = -0.015;
    shadowPlane.receiveShadow = !isSoftwareGl;
    scene.add(shadowPlane);

    // Reusable Voxel Materials: Per-Voxel-Color PBR Standard & Linearized Grayscale Depth Heatmap
    const standardMaterial = new THREE.MeshStandardMaterial({
      roughness: DEFAULT_VOXEL_MATERIAL.roughness,
      metalness: DEFAULT_VOXEL_MATERIAL.metallic
    });
    standardMaterial.customProgramCacheKey = () => 'voxel-per-color-pbr-v1';
    standardMaterial.onBeforeCompile = shader => {
      shader.vertexShader =
        'attribute float aMetalness;\nattribute float aRoughness;\nvarying float vInstanceMetalness;\nvarying float vInstanceRoughness;\n' +
        shader.vertexShader.replace(
          '#include <begin_vertex>',
          '#include <begin_vertex>\nvInstanceMetalness = aMetalness;\nvInstanceRoughness = aRoughness;'
        );
      shader.fragmentShader =
        'varying float vInstanceMetalness;\nvarying float vInstanceRoughness;\n' +
        shader.fragmentShader
          .replace(
            '#include <roughnessmap_fragment>',
            '#include <roughnessmap_fragment>\nroughnessFactor = clamp(vInstanceRoughness, 0.04, 1.0);'
          )
          .replace(
            '#include <metalnessmap_fragment>',
            '#include <metalnessmap_fragment>\nmetalnessFactor = clamp(vInstanceMetalness, 0.0, 1.0);'
          );
    };

    const depthMaterial = new THREE.ShaderMaterial({
      uniforms: {
        uNearDist: { value: 4.0 },
        uFarDist: { value: 64.0 },
        uClipDist: { value: 2.0 }
      },
      vertexShader: `
        varying float vCameraDist;
        void main() {
          vec4 localPos = vec4(position, 1.0);
          #ifdef USE_INSTANCING
            localPos = instanceMatrix * localPos;
          #endif
          vec4 mvPosition = modelViewMatrix * localPos;
          vCameraDist = -mvPosition.z;
          gl_Position = projectionMatrix * mvPosition;
        }
      `,
      fragmentShader: `
        uniform float uNearDist;
        uniform float uFarDist;
        uniform float uClipDist;
        varying float vCameraDist;
        void main() {
          float span = max(0.001, uFarDist - uNearDist);
          float normalized = clamp((vCameraDist - uNearDist) / span, 0.0, 1.0);
          float heatmap = pow(1.0 - normalized, 1.15);
          float shade = vCameraDist <= uClipDist ? 1.0 : mix(0.08, 0.94, heatmap);
          gl_FragColor = vec4(shade, shade, shade, 1.0);
        }
      `,
      toneMapped: false
    });

    // Invisible Raycasting Build Floor Plane
    const planeGeo = new THREE.PlaneGeometry(120, 120);
    const planeMat = new THREE.MeshBasicMaterial({ visible: false });
    const groundHitPlane = new THREE.Mesh(planeGeo, planeMat);
    groundHitPlane.rotation.x = -Math.PI / 2;
    scene.add(groundHitPlane);

    // Ghost Preview Mesh
    const ghostGeo = new THREE.BoxGeometry(1.03, 1.03, 1.03);
    const ghostMat = new THREE.MeshStandardMaterial({
      color: 0x38bdf8,
      transparent: true,
      opacity: 0.48,
      roughness: 0.2,
      depthWrite: false
    });
    const ghostMesh = new THREE.Mesh(ghostGeo, ghostMat);
    ghostMesh.visible = false;
    scene.add(ghostMesh);

    // Box Corner 1 Anchor & Box Preview Volume
    const boxAnchorGeo = new THREE.BoxGeometry(1.06, 1.06, 1.06);
    const boxAnchorMat = new THREE.MeshStandardMaterial({
      color: 0x38bdf8,
      transparent: true,
      opacity: 0.65,
      emissive: new THREE.Color(0x0284c7),
      emissiveIntensity: 0.5,
      depthWrite: false
    });
    const boxAnchorMesh = new THREE.Mesh(boxAnchorGeo, boxAnchorMat);
    boxAnchorMesh.visible = false;
    scene.add(boxAnchorMesh);

    const boxPreviewGeo = new THREE.BoxGeometry(1, 1, 1);
    const boxPreviewMat = new THREE.MeshStandardMaterial({
      color: 0x38bdf8,
      transparent: true,
      opacity: 0.32,
      depthWrite: false
    });
    const boxPreviewMesh = new THREE.Mesh(boxPreviewGeo, boxPreviewMat);
    boxPreviewMesh.visible = false;
    scene.add(boxPreviewMesh);

    // Symmetry Guide Planes
    const symGeo = new THREE.PlaneGeometry(32, 32);
    const symPlaneX = new THREE.Mesh(
      symGeo,
      new THREE.MeshBasicMaterial({
        color: 0xf43f5e,
        transparent: true,
        opacity: 0.1,
        side: THREE.DoubleSide,
        depthWrite: false
      })
    );
    symPlaneX.rotation.y = Math.PI / 2;
    symPlaneX.visible = false;
    scene.add(symPlaneX);

    const symPlaneY = new THREE.Mesh(
      symGeo,
      new THREE.MeshBasicMaterial({
        color: 0x10b981,
        transparent: true,
        opacity: 0.1,
        side: THREE.DoubleSide,
        depthWrite: false
      })
    );
    symPlaneY.rotation.x = Math.PI / 2;
    symPlaneY.visible = false;
    scene.add(symPlaneY);

    const symPlaneZ = new THREE.Mesh(
      symGeo,
      new THREE.MeshBasicMaterial({
        color: 0x38bdf8,
        transparent: true,
        opacity: 0.1,
        side: THREE.DoubleSide,
        depthWrite: false
      })
    );
    symPlaneZ.visible = false;
    scene.add(symPlaneZ);

    const raycaster = new THREE.Raycaster();
    const mouse = new THREE.Vector2();

    let renderBusy = false;
    let renderDirty = false;
    let animFrameId = 0;
    let lastTime = performance.now();

    const requestRender = () => {
      if (renderBusy) {
        renderDirty = true;
        return;
      }
      renderBusy = true;
      animFrameId = requestAnimationFrame((now) => {
        renderDirty = false;
        const dt = Math.min(0.1, Math.max(0.001, (now - lastTime) / 1000));
        lastTime = now;

        const state = threeRef.current;
        if (state?.camTween) {
          const lambda = 10;
          camera.position.x = THREE.MathUtils.damp(camera.position.x, state.camTween.pos.x, lambda, dt);
          camera.position.y = THREE.MathUtils.damp(camera.position.y, state.camTween.pos.y, lambda, dt);
          camera.position.z = THREE.MathUtils.damp(camera.position.z, state.camTween.pos.z, lambda, dt);
          controls.target.x = THREE.MathUtils.damp(controls.target.x, state.camTween.target.x, lambda, dt);
          controls.target.y = THREE.MathUtils.damp(controls.target.y, state.camTween.target.y, lambda, dt);
          controls.target.z = THREE.MathUtils.damp(controls.target.z, state.camTween.target.z, lambda, dt);

          const remaining =
            camera.position.distanceTo(state.camTween.pos) +
            controls.target.distanceTo(state.camTween.target);
          if (remaining < 0.03) {
            camera.position.copy(state.camTween.pos);
            controls.target.copy(state.camTween.target);
            state.camTween = null;
          } else {
            renderDirty = true;
          }
        }

        controls.update();

        // Update depth heatmap camera-distance bounds without heap allocations
        if (depthPreviewRef.current && state) {
          const camDist = camera.position.distanceTo(controls.target);
          const span = Math.max(8, gridSizeRef.current * 0.75);
          const nearDist = Math.max(camera.near, camDist - span * 0.7);
          const farDist = Math.max(nearDist + 4.0, camDist + span * 0.7);
          state.depthMaterial.uniforms.uNearDist.value = nearDist;
          state.depthMaterial.uniforms.uFarDist.value = farDist;
          state.depthMaterial.uniforms.uClipDist.value = camera.near + 2.0;
        }

        renderer.render(scene, camera);
        renderBusy = false;
        if (renderDirty || controls.autoRotate) {
          requestRender();
        }
      });
    };

    const handleControlStart = () => {
      if (threeRef.current) {
        threeRef.current.camTween = null;
      }
    };

    controls.addEventListener('change', requestRender);
    controls.addEventListener('start', handleControlStart);

    threeRef.current = {
      scene,
      camera,
      renderer,
      controls,
      instancedMesh: null,
      standardMaterial,
      depthMaterial,
      shadowPlane,
      gridHelper: null,
      baseGridHelper: null,
      ghostMesh,
      boxAnchorMesh,
      boxPreviewMesh,
      symPlaneX,
      symPlaneY,
      symPlaneZ,
      raycaster,
      mouse,
      plane: groundHitPlane,
      isSoftwareGl,
      camTween: null,
      requestRender
    };

    const handleResize = () => {
      if (!container || !threeRef.current) return;
      const rw = Math.max(1, container.clientWidth);
      const rh = Math.max(1, container.clientHeight);
      camera.aspect = rw / rh;
      camera.updateProjectionMatrix();
      renderer.setSize(rw, rh);
      threeRef.current.requestRender();
    };

    const resizeObserver = new ResizeObserver(handleResize);
    resizeObserver.observe(container);
    window.addEventListener('resize', handleResize);
    requestRender();

    return () => {
      cancelAnimationFrame(animFrameId);
      resizeObserver.disconnect();
      window.removeEventListener('resize', handleResize);
      controls.removeEventListener('change', requestRender);
      controls.removeEventListener('start', handleControlStart);
      controls.dispose();
      standardMaterial.dispose();
      depthMaterial.dispose();
      shadowGeo.dispose();
      shadowMat.dispose();
      planeGeo.dispose();
      planeMat.dispose();
      ghostGeo.dispose();
      ghostMat.dispose();
      boxAnchorGeo.dispose();
      boxAnchorMat.dispose();
      boxPreviewGeo.dispose();
      boxPreviewMat.dispose();
      symGeo.dispose();
      (symPlaneX.material as THREE.Material).dispose();
      (symPlaneY.material as THREE.Material).dispose();
      (symPlaneZ.material as THREE.Material).dispose();
      renderer.dispose();
      if (container.contains(renderer.domElement)) {
        container.removeChild(renderer.domElement);
      }
    };
  }, []);

  // Sync autoRotate state
  useEffect(() => {
    if (threeRef.current) {
      threeRef.current.controls.autoRotate = autoRotate;
      threeRef.current.controls.autoRotateSpeed = 1.8;
      threeRef.current.requestRender();
    }
  }, [autoRotate]);

  // Sync Depth Preview mode (grayscale camera-distance heatmap + clipping inspection zoom)
  useEffect(() => {
    const state = threeRef.current;
    if (!state) return;

    const bgHex = depthPreview ? 0x04060b : 0x090d16;
    if (state.scene.background instanceof THREE.Color) {
      state.scene.background.setHex(bgHex);
    }
    if (state.scene.fog instanceof THREE.Fog) {
      state.scene.fog.color.setHex(bgHex);
    }
    state.shadowPlane.visible = !depthPreview;
    state.controls.minDistance = depthPreview ? 1.5 : 5;

    if (state.instancedMesh) {
      state.instancedMesh.material = depthPreview ? state.depthMaterial : state.standardMaterial;
    }
    state.requestRender();
  }, [depthPreview]);

  // Sync Floor Grid, Elevated Slice Plane, and Symmetry Planes
  useEffect(() => {
    const state = threeRef.current;
    if (!state) return;
    const { scene, plane, requestRender } = state;

    if (state.gridHelper) {
      scene.remove(state.gridHelper);
      state.gridHelper.geometry.dispose();
      (state.gridHelper.material as THREE.Material).dispose();
      state.gridHelper = null;
    }
    if (state.baseGridHelper) {
      scene.remove(state.baseGridHelper);
      state.baseGridHelper.geometry.dispose();
      (state.baseGridHelper.material as THREE.Material).dispose();
      state.baseGridHelper = null;
    }

    const activeGrid = new THREE.GridHelper(
      gridSize,
      gridSize,
      sliceY > 0 ? 0x818cf8 : 0x38bdf8,
      sliceY > 0 ? 0x312e81 : 0x1e293b
    );
    activeGrid.position.y = sliceY + 0.005;
    activeGrid.visible = showGrid;
    scene.add(activeGrid);
    state.gridHelper = activeGrid;

    if (sliceY > 0 && showGrid) {
      const refGrid = new THREE.GridHelper(gridSize, gridSize, 0x334155, 0x0f172a);
      refGrid.position.y = 0.002;
      (refGrid.material as THREE.Material).transparent = true;
      (refGrid.material as THREE.Material).opacity = 0.35;
      scene.add(refGrid);
      state.baseGridHelper = refGrid;
    }

    plane.position.y = sliceY;

    // Update symmetry guide planes
    const half = gridSize / 2;
    state.symPlaneX.visible = Boolean(toolSettings.voxelSymmetryX);
    state.symPlaneX.position.set(0, half, 0);
    state.symPlaneX.scale.set(gridSize / 32, gridSize / 32, 1);

    state.symPlaneY.visible = Boolean(toolSettings.voxelSymmetryY);
    state.symPlaneY.position.set(0, half, 0);
    state.symPlaneY.scale.set(gridSize / 32, gridSize / 32, 1);

    state.symPlaneZ.visible = Boolean(toolSettings.voxelSymmetryZ);
    state.symPlaneZ.position.set(0, half, 0);
    state.symPlaneZ.scale.set(gridSize / 32, gridSize / 32, 1);

    requestRender();
  }, [gridSize, showGrid, sliceY, toolSettings.voxelSymmetryX, toolSettings.voxelSymmetryY, toolSettings.voxelSymmetryZ]);

  // Sync Voxels InstancedMesh
  useEffect(() => {
    const state = threeRef.current;
    if (!state) return;
    const { scene, requestRender } = state;

    if (state.instancedMesh) {
      scene.remove(state.instancedMesh);
      state.instancedMesh.geometry.dispose();
      state.instancedMesh = null;
    }

    if (voxels.length === 0) {
      requestRender();
      return;
    }

    const geo = new THREE.BoxGeometry(1, 1, 1);
    const activeMat = depthPreviewRef.current ? state.depthMaterial : state.standardMaterial;
    const matMap = voxelMaterialsRef.current;
    const metalnessArr = new Float32Array(voxels.length);
    const roughnessArr = new Float32Array(voxels.length);

    const mesh = new THREE.InstancedMesh(geo, activeMat, voxels.length);
    mesh.castShadow = !state.isSoftwareGl;
    mesh.receiveShadow = !state.isSoftwareGl;

    const halfGrid = gridSize / 2;
    for (let i = 0; i < voxels.length; i++) {
      const v = voxels[i];
      _mat4.makeTranslation(v.x - halfGrid + 0.5, v.y + 0.5, v.z - halfGrid + 0.5);
      mesh.setMatrixAt(i, _mat4);
      _color.set(v.color);
      mesh.setColorAt(i, _color);
      const props = matMap[normalizeVoxelColorKey(v.color)] ?? DEFAULT_VOXEL_MATERIAL;
      metalnessArr[i] = props.metallic;
      roughnessArr[i] = props.roughness;
    }

    geo.setAttribute('aMetalness', new THREE.InstancedBufferAttribute(metalnessArr, 1));
    geo.setAttribute('aRoughness', new THREE.InstancedBufferAttribute(roughnessArr, 1));

    mesh.instanceMatrix.needsUpdate = true;
    if (mesh.instanceColor) mesh.instanceColor.needsUpdate = true;
    mesh.computeBoundingSphere();

    scene.add(mesh);
    state.instancedMesh = mesh;
    requestRender();
  }, [voxels, gridSize]);

  // Update per-instance PBR metallic/roughness buffers in-place without geometry rebuilds
  useEffect(() => {
    const state = threeRef.current;
    const mesh = state?.instancedMesh;
    if (!state || !mesh) return;
    const aMetal = mesh.geometry.getAttribute('aMetalness') as THREE.InstancedBufferAttribute | undefined;
    const aRough = mesh.geometry.getAttribute('aRoughness') as THREE.InstancedBufferAttribute | undefined;
    if (!aMetal || !aRough) return;

    const metalArray = aMetal.array as Float32Array;
    const roughArray = aRough.array as Float32Array;
    const count = Math.min(voxels.length, metalArray.length);
    for (let i = 0; i < count; i++) {
      const props = voxelMaterials[normalizeVoxelColorKey(voxels[i].color)] ?? DEFAULT_VOXEL_MATERIAL;
      metalArray[i] = props.metallic;
      roughArray[i] = props.roughness;
    }
    aMetal.needsUpdate = true;
    aRough.needsUpdate = true;
    state.requestRender();
  }, [voxelMaterials, voxels]);

  // Sync Box Corner Anchor Visual
  useEffect(() => {
    const state = threeRef.current;
    if (!state) return;
    const halfGrid = gridSize / 2;
    if (boxStart && activeVoxelTool === 'box') {
      state.boxAnchorMesh.position.set(
        boxStart.x - halfGrid + 0.5,
        boxStart.y + 0.5,
        boxStart.z - halfGrid + 0.5
      );
      const isEraseBox = toolSettings.voxelBoxAction === 'erase';
      (state.boxAnchorMesh.material as THREE.MeshStandardMaterial).color.set(isEraseBox ? 0xf43f5e : 0x38bdf8);
      state.boxAnchorMesh.visible = true;
    } else {
      state.boxAnchorMesh.visible = false;
      state.boxPreviewMesh.visible = false;
    }
    state.requestRender();
  }, [boxStart, activeVoxelTool, gridSize, toolSettings.voxelBoxAction]);

  // Raycast helper
  const getPointerIntersection = useCallback((clientX: number, clientY: number) => {
    if (!threeRef.current || !mountRef.current) return null;
    const rect = mountRef.current.getBoundingClientRect();
    const { raycaster, mouse, camera, instancedMesh, plane } = threeRef.current;

    mouse.x = ((clientX - rect.left) / rect.width) * 2 - 1;
    mouse.y = -((clientY - rect.top) / rect.height) * 2 + 1;

    raycaster.setFromCamera(mouse, camera);

    if (instancedMesh) {
      const hits = raycaster.intersectObject(instancedMesh);
      if (hits.length > 0 && hits[0].instanceId !== undefined) {
        return {
          type: 'voxel' as const,
          hit: hits[0],
          instanceId: hits[0].instanceId
        };
      }
    }

    const planeHits = raycaster.intersectObject(plane);
    if (planeHits.length > 0) {
      return {
        type: 'plane' as const,
        hit: planeHits[0],
        point: planeHits[0].point
      };
    }

    return null;
  }, []);

  // Resolve voxel target coordinates for a raycast hit + tool
  const resolveTargetCoord = useCallback(
    (inter: NonNullable<ReturnType<typeof getPointerIntersection>>, tool: VoxelToolType): { x: number; y: number; z: number; voxelColor?: string } | null => {
      const gSize = gridSizeRef.current;
      const halfGrid = gSize / 2;
      const curSliceY = Math.min(gSize - 1, Math.max(0, toolSettingsRef.current.voxelSliceY ?? 0));

      if (inter.type === 'voxel') {
        const targetVoxel = voxelsRef.current[inter.instanceId];
        if (!targetVoxel) return null;

        const isBoxErase = tool === 'box' && toolSettingsRef.current.voxelBoxAction === 'erase';
        if (tool === 'erase' || tool === 'paint' || tool === 'picker' || isBoxErase) {
          return { x: targetVoxel.x, y: targetVoxel.y, z: targetVoxel.z, voxelColor: targetVoxel.color };
        }

        // Add or Box-Fill: step along hit face normal
        const normal = inter.hit.face?.normal || _vec3A.set(0, 1, 0);
        const nx = targetVoxel.x + Math.round(normal.x);
        const ny = targetVoxel.y + Math.round(normal.y);
        const nz = targetVoxel.z + Math.round(normal.z);
        if (nx >= 0 && nx < gSize && ny >= 0 && ny < gSize && nz >= 0 && nz < gSize) {
          return { x: nx, y: ny, z: nz };
        }
        return null;
      }

      if (inter.type === 'plane' && (tool === 'add' || (tool === 'box' && toolSettingsRef.current.voxelBoxAction !== 'erase'))) {
        const gx = Math.floor(inter.point.x + halfGrid);
        const gz = Math.floor(inter.point.z + halfGrid);
        if (gx >= 0 && gx < gSize && gz >= 0 && gz < gSize) {
          return { x: gx, y: curSliceY, z: gz };
        }
      }

      return null;
    },
    []
  );

  // Hover Ghost & Box Preview
  const handlePointerMove = (e: React.PointerEvent) => {
    if (!threeRef.current) return;
    if (e.pointerType === 'touch' && activePointersRef.current.size > 1) return;

    const { ghostMesh, boxPreviewMesh, requestRender } = threeRef.current;
    const tool = activeToolRef.current;

    if (tool === 'camera') {
      ghostMesh.visible = false;
      boxPreviewMesh.visible = false;
      requestRender();
      return;
    }

    const inter = getPointerIntersection(e.clientX, e.clientY);
    if (!inter) {
      ghostMesh.visible = false;
      boxPreviewMesh.visible = false;
      requestRender();
      return;
    }

    const coord = resolveTargetCoord(inter, tool);
    if (!coord) {
      ghostMesh.visible = false;
      boxPreviewMesh.visible = false;
      requestRender();
      return;
    }

    const gSize = gridSizeRef.current;
    const halfGrid = gSize / 2;
    const brushSize =
      tool === 'add' || tool === 'erase' || (tool === 'paint' && (toolSettingsRef.current.voxelPaintScope ?? 'single') === 'single')
        ? Math.max(1, Math.min(3, toolSettingsRef.current.voxelBrushSize ?? 1))
        : 1;

    if (tool === 'box' && boxStartRef.current) {
      const start = boxStartRef.current;
      const minX = Math.min(start.x, coord.x);
      const maxX = Math.max(start.x, coord.x);
      const minY = Math.min(start.y, coord.y);
      const maxY = Math.max(start.y, coord.y);
      const minZ = Math.min(start.z, coord.z);
      const maxZ = Math.max(start.z, coord.z);

      const sx = maxX - minX + 1;
      const sy = maxY - minY + 1;
      const sz = maxZ - minZ + 1;

      boxPreviewMesh.scale.set(sx + 0.04, sy + 0.04, sz + 0.04);
      boxPreviewMesh.position.set(
        minX + sx / 2 - halfGrid,
        minY + sy / 2,
        minZ + sz / 2 - halfGrid
      );
      const isEraseBox = toolSettingsRef.current.voxelBoxAction === 'erase';
      (boxPreviewMesh.material as THREE.MeshStandardMaterial).color.set(
        isEraseBox ? 0xf43f5e : activeColorRef.current
      );
      boxPreviewMesh.visible = true;
      ghostMesh.visible = false;
      requestRender();
      return;
    }

    boxPreviewMesh.visible = false;
    const visualScale = brushSize === 1 ? 1.03 : brushSize + 0.04;
    const offsetEven = brushSize === 2 ? 0.5 : 0;
    ghostMesh.scale.set(visualScale, visualScale, visualScale);
    ghostMesh.position.set(
      coord.x - halfGrid + 0.5 + offsetEven,
      coord.y + 0.5 + offsetEven,
      coord.z - halfGrid + 0.5 + offsetEven
    );

    const ghostColor =
      tool === 'erase' || (tool === 'box' && toolSettingsRef.current.voxelBoxAction === 'erase')
        ? 0xf43f5e
        : tool === 'picker'
        ? 0xfacc15
        : activeColorRef.current;
    (ghostMesh.material as THREE.MeshStandardMaterial).color.set(ghostColor);
    ghostMesh.visible = true;
    requestRender();
  };

  const activePointersRef = useRef<Set<number>>(new Set());
  const pointerDownRef = useRef<{ id: number; x: number; y: number; time: number } | null>(null);

  const handlePointerDown = (e: React.PointerEvent) => {
    activePointersRef.current.add(e.pointerId);

    // Cancel pending tap if multi-touch gesture starts (pinch/pan)
    if (activePointersRef.current.size > 1) {
      pointerDownRef.current = null;
      if (threeRef.current?.ghostMesh) {
        threeRef.current.ghostMesh.visible = false;
        threeRef.current.requestRender();
      }
      return;
    }

    if (e.button !== 0 && e.pointerType === 'mouse') return;
    pointerDownRef.current = {
      id: e.pointerId,
      x: e.clientX,
      y: e.clientY,
      time: performance.now()
    };
  };

  const handlePointerCancel = (e: React.PointerEvent) => {
    activePointersRef.current.delete(e.pointerId);
    pointerDownRef.current = null;
  };

  // Expand a coordinate across enabled X/Y/Z symmetry mirrors
  const expandSymmetryCoords = (x: number, y: number, z: number, gSize: number, settings: ToolSettings) => {
    const xs = settings.voxelSymmetryX ? [x, gSize - 1 - x] : [x];
    const ys = settings.voxelSymmetryY ? [y, gSize - 1 - y] : [y];
    const zs = settings.voxelSymmetryZ ? [z, gSize - 1 - z] : [z];
    const results: { x: number; y: number; z: number }[] = [];
    const seen = new Set<string>();

    for (const cx of xs) {
      for (const cy of ys) {
        for (const cz of zs) {
          if (cx < 0 || cx >= gSize || cy < 0 || cy >= gSize || cz < 0 || cz >= gSize) continue;
          const key = `${cx},${cy},${cz}`;
          if (!seen.has(key)) {
            seen.add(key);
            results.push({ x: cx, y: cy, z: cz });
          }
        }
      }
    }
    return results;
  };

  // Expand a voxel brush cluster (size 1, 2, or 3)
  const expandBrushCluster = (cx: number, cy: number, cz: number, brushSize: number, gSize: number) => {
    if (brushSize <= 1) return [{ x: cx, y: cy, z: cz }];
    const offsets = brushSize === 2 ? [0, 1] : [-1, 0, 1];
    const coords: { x: number; y: number; z: number }[] = [];
    for (const dx of offsets) {
      for (const dy of offsets) {
        for (const dz of offsets) {
          const nx = cx + dx;
          const ny = cy + dy;
          const nz = cz + dz;
          if (nx >= 0 && nx < gSize && ny >= 0 && ny < gSize && nz >= 0 && nz < gSize) {
            coords.push({ x: nx, y: ny, z: nz });
          }
        }
      }
    }
    return coords;
  };

  const handlePointerUp = (e: React.PointerEvent) => {
    activePointersRef.current.delete(e.pointerId);
    const down = pointerDownRef.current;
    pointerDownRef.current = null;

    if (!down || down.id !== e.pointerId) return;
    const dist = Math.hypot(e.clientX - down.x, e.clientY - down.y);
    const elapsed = performance.now() - down.time;

    // Treat drags (> 10px) or long-holds as camera orbit gestures, never accidental voxel edits
    if (dist > 10 || elapsed > 500) return;

    const tool = activeToolRef.current;
    if (tool === 'camera') return;

    const inter = getPointerIntersection(e.clientX, e.clientY);
    if (!inter) return;

    const coord = resolveTargetCoord(inter, tool);
    if (!coord) return;

    const gSize = gridSizeRef.current;
    const settings = toolSettingsRef.current;
    const voxelMap = new Map<string, Voxel>();
    for (const v of voxelsRef.current) {
      voxelMap.set(`${v.x},${v.y},${v.z}`, v);
    }

    if (tool === 'picker') {
      if (coord.voxelColor) {
        onColorPick(coord.voxelColor);
        if (settings.voxelPickerAutoSwitch !== false) {
          onSelectVoxelTool('add');
        }
      }
      return;
    }

    if (tool === 'box') {
      if (!boxStartRef.current) {
        setBoxStart({ x: coord.x, y: coord.y, z: coord.z });
        return;
      }

      const start = boxStartRef.current;
      const minX = Math.min(start.x, coord.x);
      const maxX = Math.max(start.x, coord.x);
      const minY = Math.min(start.y, coord.y);
      const maxY = Math.max(start.y, coord.y);
      const minZ = Math.min(start.z, coord.z);
      const maxZ = Math.max(start.z, coord.z);
      const hollow = Boolean(settings.voxelBoxHollow);
      const isEraseBox = settings.voxelBoxAction === 'erase';

      for (let bx = minX; bx <= maxX; bx++) {
        for (let by = minY; by <= maxY; by++) {
          for (let bz = minZ; bz <= maxZ; bz++) {
            if (hollow && bx > minX && bx < maxX && by > minY && by < maxY && bz > minZ && bz < maxZ) {
              continue;
            }
            const symCoords = expandSymmetryCoords(bx, by, bz, gSize, settings);
            for (const sc of symCoords) {
              const key = `${sc.x},${sc.y},${sc.z}`;
              if (isEraseBox) {
                voxelMap.delete(key);
              } else {
                voxelMap.set(key, { x: sc.x, y: sc.y, z: sc.z, color: activeColorRef.current });
              }
            }
          }
        }
      }

      setBoxStart(null);
      onUpdateVoxels(Array.from(voxelMap.values()));
      return;
    }

    const brushSize = Math.max(1, Math.min(3, settings.voxelBrushSize ?? 1));

    if (tool === 'add') {
      const cluster = expandBrushCluster(coord.x, coord.y, coord.z, brushSize, gSize);
      for (const c of cluster) {
        const symCoords = expandSymmetryCoords(c.x, c.y, c.z, gSize, settings);
        for (const sc of symCoords) {
          voxelMap.set(`${sc.x},${sc.y},${sc.z}`, {
            x: sc.x,
            y: sc.y,
            z: sc.z,
            color: activeColorRef.current
          });
        }
      }
      onUpdateVoxels(Array.from(voxelMap.values()));
      return;
    }

    if (tool === 'erase') {
      const cluster = expandBrushCluster(coord.x, coord.y, coord.z, brushSize, gSize);
      for (const c of cluster) {
        const symCoords = expandSymmetryCoords(c.x, c.y, c.z, gSize, settings);
        for (const sc of symCoords) {
          voxelMap.delete(`${sc.x},${sc.y},${sc.z}`);
        }
      }
      onUpdateVoxels(Array.from(voxelMap.values()));
      return;
    }

    if (tool === 'paint') {
      const paintScope = settings.voxelPaintScope ?? 'single';
      const targetColor = coord.voxelColor?.toLowerCase();
      if (!targetColor) return;

      if (paintScope === 'color') {
        const nextColor = activeColorRef.current;
        const updated = voxelsRef.current.map(v =>
          v.color.toLowerCase() === targetColor ? { ...v, color: nextColor } : v
        );
        onUpdateVoxels(updated);
        return;
      }

      if (paintScope === 'connected') {
        const queue: { x: number; y: number; z: number }[] = [{ x: coord.x, y: coord.y, z: coord.z }];
        const visited = new Set<string>([`${coord.x},${coord.y},${coord.z}`]);
        const neighbors = [
          [1, 0, 0],
          [-1, 0, 0],
          [0, 1, 0],
          [0, -1, 0],
          [0, 0, 1],
          [0, 0, -1]
        ];

        while (queue.length > 0) {
          const curr = queue.shift()!;
          const symCoords = expandSymmetryCoords(curr.x, curr.y, curr.z, gSize, settings);
          for (const sc of symCoords) {
            const symKey = `${sc.x},${sc.y},${sc.z}`;
            if (voxelMap.has(symKey)) {
              voxelMap.set(symKey, { ...sc, color: activeColorRef.current });
            }
          }

          for (const [dx, dy, dz] of neighbors) {
            const nx = curr.x + dx;
            const ny = curr.y + dy;
            const nz = curr.z + dz;
            const nKey = `${nx},${ny},${nz}`;
            if (!visited.has(nKey)) {
              const neighbor = voxelMap.get(nKey);
              if (neighbor && neighbor.color.toLowerCase() === targetColor) {
                visited.add(nKey);
                queue.push({ x: nx, y: ny, z: nz });
              }
            }
          }
        }
        onUpdateVoxels(Array.from(voxelMap.values()));
        return;
      }

      // Default: single or brush-sized surface paint on existing voxels
      const cluster = expandBrushCluster(coord.x, coord.y, coord.z, brushSize, gSize);
      for (const c of cluster) {
        const symCoords = expandSymmetryCoords(c.x, c.y, c.z, gSize, settings);
        for (const sc of symCoords) {
          const key = `${sc.x},${sc.y},${sc.z}`;
          if (voxelMap.has(key)) {
            voxelMap.set(key, { x: sc.x, y: sc.y, z: sc.z, color: activeColorRef.current });
          }
        }
      }
      onUpdateVoxels(Array.from(voxelMap.values()));
    }
  };

  // Programmatic Camera Controls (with smooth exponential damping on presets/reset)
  const handleRotateCamera = useCallback((deltaAzimuth: number, deltaPolar: number) => {
    if (!threeRef.current) return;
    threeRef.current.camTween = null;
    const { camera, controls, requestRender } = threeRef.current;
    _vec3A.copy(camera.position).sub(controls.target);
    const spherical = new THREE.Spherical().setFromVector3(_vec3A);
    spherical.theta += deltaAzimuth;
    spherical.phi = Math.max(0.05, Math.min(Math.PI / 2 + 0.1, spherical.phi + deltaPolar));
    _vec3A.setFromSpherical(spherical);
    camera.position.copy(controls.target).add(_vec3A);
    camera.lookAt(controls.target);
    controls.update();
    requestRender();
  }, []);

  const handlePanCamera = useCallback((deltaX: number, deltaY: number) => {
    if (!threeRef.current) return;
    threeRef.current.camTween = null;
    const { camera, controls, requestRender } = threeRef.current;
    camera.matrix.extractBasis(_vec3A, _vec3B, new THREE.Vector3());
    controls.target.addScaledVector(_vec3A, deltaX);
    camera.position.addScaledVector(_vec3A, deltaX);
    controls.target.addScaledVector(_vec3B, deltaY);
    camera.position.addScaledVector(_vec3B, deltaY);
    controls.update();
    requestRender();
  }, []);

  const handleZoomCamera = useCallback((delta: number) => {
    if (!threeRef.current) return;
    threeRef.current.camTween = null;
    const { camera, controls, requestRender } = threeRef.current;
    _vec3A.subVectors(camera.position, controls.target);
    const dist = _vec3A.length();
    const newDist = Math.max(controls.minDistance, Math.min(controls.maxDistance, dist - delta));
    _vec3A.normalize().multiplyScalar(newDist);
    camera.position.copy(controls.target).add(_vec3A);
    controls.update();
    requestRender();
  }, []);

  const handleResetCamera = useCallback(() => {
    if (!threeRef.current) return;
    threeRef.current.camTween = {
      target: new THREE.Vector3(0, 4, 0),
      pos: new THREE.Vector3(22, 18, 26)
    };
    threeRef.current.requestRender();
  }, []);

  const handleSetViewPreset = useCallback((preset: ViewPreset) => {
    if (!threeRef.current) return;
    const target = threeRef.current.controls.target.clone();
    const dist = 32;
    const pos = new THREE.Vector3();

    switch (preset) {
      case 'iso':
        pos.set(target.x + 22, target.y + 18, target.z + 26);
        break;
      case 'front':
        pos.set(target.x, target.y + 2, target.z + dist);
        break;
      case 'back':
        pos.set(target.x, target.y + 2, target.z - dist);
        break;
      case 'right':
        pos.set(target.x + dist, target.y + 2, target.z);
        break;
      case 'left':
        pos.set(target.x - dist, target.y + 2, target.z);
        break;
      case 'top':
        pos.set(target.x, target.y + dist, target.z + 0.01);
        break;
    }

    threeRef.current.camTween = { target, pos };
    threeRef.current.requestRender();
  }, []);

  const activeSymLabel = [
    toolSettings.voxelSymmetryX ? 'X' : null,
    toolSettings.voxelSymmetryY ? 'Y' : null,
    toolSettings.voxelSymmetryZ ? 'Z' : null
  ]
    .filter(Boolean)
    .join('·');

  return (
    <div className="relative w-full h-full overflow-hidden bg-slate-950 select-none">
      {/* Three.js Isolated WebGL Canvas Container */}
      <div
        ref={mountRef}
        className={`w-full h-full ${
          activeVoxelTool === 'camera' ? 'cursor-grab active:cursor-grabbing' : 'cursor-crosshair'
        }`}
        onPointerMove={handlePointerMove}
        onPointerDown={handlePointerDown}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerCancel}
        onPointerLeave={() => {
          if (threeRef.current?.ghostMesh) {
            threeRef.current.ghostMesh.visible = false;
            threeRef.current.boxPreviewMesh.visible = false;
            threeRef.current.requestRender();
          }
        }}
      />

      {/* Quiet Unboxed Top-Left Telemetry (Zero pill boxes, zero viewport occlusion) */}
      <div className="absolute top-3.5 left-4 z-10 pointer-events-none flex flex-col gap-0.5">
        <div className="text-xs font-mono tabular-nums text-slate-300 flex items-center gap-2">
          <span className="text-white font-semibold">{voxels.length} voxels</span>
          <span className="text-slate-600" aria-hidden="true">·</span>
          <span className="text-slate-400">{gridSize}³</span>
        </div>
        {(sliceY > 0 || activeSymLabel || activeVoxelTool === 'camera' || depthPreview) && (
          <div className="text-[11px] font-mono tabular-nums text-sky-400 flex items-center gap-2 flex-wrap">
            {sliceY > 0 && <span>Floor Y:{sliceY}</span>}
            {activeSymLabel && <span>Sym {activeSymLabel}</span>}
            {activeVoxelTool === 'camera' && <span className="text-indigo-300">Orbit Lock</span>}
            {depthPreview && (
              <span className="text-slate-200 flex items-center gap-1.5">
                <span>Depth</span>
                <span className="inline-block w-12 h-2 rounded-xs bg-gradient-to-r from-white via-slate-400 to-slate-900 border border-slate-700" />
                <span className="text-[10px] text-slate-400">Near→Far</span>
              </span>
            )}
          </div>
        )}
      </div>

      {/* Compact Top-Right Camera Navigator, Material Settings & Depth Preview Toggle */}
      <CameraNavigator3D
        onRotateCamera={handleRotateCamera}
        onPanCamera={handlePanCamera}
        onZoomCamera={handleZoomCamera}
        onResetCamera={handleResetCamera}
        onSetViewPreset={handleSetViewPreset}
        isInspectMode={activeVoxelTool === 'camera'}
        onToggleInspectMode={() => onSelectVoxelTool(activeVoxelTool === 'camera' ? 'add' : 'camera')}
        autoRotate={autoRotate}
        onToggleAutoRotate={() => onUpdateToolSettings({ voxelAutoRotate: !autoRotate })}
        depthPreview={depthPreview}
        onToggleDepthPreview={() => onUpdateToolSettings({ voxelDepthPreview: !depthPreview })}
        showMaterialPanel={showMaterialPanel}
        onToggleMaterialPanel={() => setShowMaterialPanel(prev => !prev)}
      />

      {/* Per-Voxel-Color Material Settings Panel */}
      {showMaterialPanel && (
        <div className="absolute top-16 right-3 z-30 max-h-[calc(100%-4.75rem)] overflow-y-auto pointer-events-auto rounded-3xl">
          <MaterialSettingsPanel
            voxels={voxels}
            activeColor={activeColor}
            voxelMaterials={voxelMaterials}
            onUpdateVoxelMaterials={next => onUpdateToolSettings({ voxelMaterials: next })}
            onClose={() => setShowMaterialPanel(false)}
          />
        </div>
      )}

      {/* Box Tool Corner-2 Prompt */}
      {activeVoxelTool === 'box' && boxStart && (
        <div
          className="absolute bottom-3 left-1/2 -translate-x-1/2 z-20 flex items-center gap-2.5 bg-slate-900 border border-sky-500/50 rounded-2xl px-3.5 py-2 shadow-2xl text-xs"
          onPointerDown={e => e.stopPropagation()}
        >
          <span className="font-mono tabular-nums text-sky-300">
            Corner 1 ({boxStart.x}, {boxStart.y}, {boxStart.z}) · Tap 2nd corner
          </span>
          <button
            onClick={() => setBoxStart(null)}
            aria-label="Cancel Box Corner"
            className="p-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      )}

      {/* Unobtrusive Empty-Scene Quick Start */}
      {voxels.length === 0 && activeVoxelTool !== 'box' && (
        <div
          className="absolute bottom-3 left-1/2 -translate-x-1/2 z-20 flex items-center gap-2 bg-slate-900/95 border border-slate-800 rounded-2xl px-3 py-1.5 shadow-xl text-xs"
          onPointerDown={e => e.stopPropagation()}
        >
          <span className="text-slate-300 whitespace-nowrap">Tap grid to place</span>
          <span className="text-slate-600" aria-hidden="true">·</span>
          <button
            onClick={onExtrude2D}
            className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white font-semibold active:scale-95 transition-all whitespace-nowrap"
          >
            <Wand2 className="w-3.5 h-3.5" />
            <span>Extrude 2D</span>
          </button>
        </div>
      )}
    </div>
  );
};

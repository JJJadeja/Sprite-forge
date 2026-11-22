import { useRef, useCallback, useEffect } from 'react';

interface ToolHoldHandlers {
  onPointerDown: (e: React.PointerEvent) => void;
  onPointerMove: (e: React.PointerEvent) => void;
  onPointerUp: () => void;
  onPointerLeave: () => void;
  onPointerCancel: () => void;
  onClick: (e: React.MouseEvent) => void;
  onContextMenu: (e: React.MouseEvent) => void;
}

interface UseToolHoldOptions {
  holdDelayMs?: number;
  haptics?: boolean;
}

/**
 * Provides modern Tap-to-Select + Tap-and-Hold / Right-Click / Re-tap-to-Configure
 * behavior for tool buttons without polluting DOM elements with non-standard props.
 */
export function useToolHold<T extends string>(
  activeItem: T,
  onSelect: (item: T) => void,
  onOpenSetup: (item: T) => void,
  options: UseToolHoldOptions = {}
) {
  const { holdDelayMs = 300, haptics = false } = options;
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const startPosRef = useRef<{ x: number; y: number } | null>(null);
  const holdTriggeredRef = useRef<boolean>(false);

  const clearTimer = useCallback(() => {
    if (timerRef.current !== null) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    startPosRef.current = null;
  }, []);

  useEffect(() => {
    return () => clearTimer();
  }, [clearTimer]);

  const getHandlers = useCallback(
    (item: T): ToolHoldHandlers => ({
      onPointerDown: (e: React.PointerEvent) => {
        if (e.button === 2) return; // handled by onContextMenu
        clearTimer();
        holdTriggeredRef.current = false;
        startPosRef.current = { x: e.clientX, y: e.clientY };

        timerRef.current = setTimeout(() => {
          holdTriggeredRef.current = true;
          timerRef.current = null;
          if (haptics && typeof navigator !== 'undefined' && navigator.vibrate) {
            navigator.vibrate(18);
          }
          onSelect(item);
          onOpenSetup(item);
        }, holdDelayMs);
      },
      onPointerMove: (e: React.PointerEvent) => {
        if (!startPosRef.current || timerRef.current === null) return;
        const dist = Math.hypot(
          e.clientX - startPosRef.current.x,
          e.clientY - startPosRef.current.y
        );
        if (dist > 10) {
          clearTimer();
        }
      },
      onPointerUp: clearTimer,
      onPointerLeave: clearTimer,
      onPointerCancel: clearTimer,
      onClick: (e: React.MouseEvent) => {
        if (holdTriggeredRef.current) {
          e.preventDefault();
          e.stopPropagation();
          holdTriggeredRef.current = false;
          return;
        }
        if (activeItem === item) {
          onOpenSetup(item);
        } else {
          onSelect(item);
        }
      },
      onContextMenu: (e: React.MouseEvent) => {
        e.preventDefault();
        e.stopPropagation();
        clearTimer();
        onSelect(item);
        onOpenSetup(item);
      }
    }),
    [activeItem, onSelect, onOpenSetup, holdDelayMs, haptics, clearTimer]
  );

  return { getHandlers };
}

import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useConnection } from "@/hooks/use-health";
import { getServices } from "@/services";

function useApiMode(answers: boolean[]) {
  const isUp = vi.fn(async () => answers.shift() ?? answers[answers.length - 1] ?? true);
  Object.assign(getServices(), { dataSource: "api", health: { isUp } });
  return isUp;
}

describe("useConnection", () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it("does not poll with mock data and always reports up", () => {
    const isUp = vi.spyOn(getServices().health, "isUp");

    const { result } = renderHook(() => useConnection());

    expect(result.current).toBe("up");
    expect(isUp).not.toHaveBeenCalled();
  });

  it("checks at once, then every 30 seconds while the server answers", async () => {
    const isUp = useApiMode([true]);
    const { result } = renderHook(() => useConnection());
    expect(result.current).toBe("checking");

    await act(async () => { await vi.advanceTimersByTimeAsync(0); });
    expect(result.current).toBe("up");
    expect(isUp).toHaveBeenCalledTimes(1);

    await act(async () => { await vi.advanceTimersByTimeAsync(29_999); });
    expect(isUp).toHaveBeenCalledTimes(1);
    await act(async () => { await vi.advanceTimersByTimeAsync(1); });
    expect(isUp).toHaveBeenCalledTimes(2);
  });

  it("backs off while the server is down and recovers", async () => {
    const isUp = useApiMode([false, false, false, true]);
    const { result } = renderHook(() => useConnection());

    await act(async () => { await vi.advanceTimersByTimeAsync(0); });
    expect(result.current).toBe("down");
    await act(async () => { await vi.advanceTimersByTimeAsync(5_000); }); // retry after 5 s
    expect(isUp).toHaveBeenCalledTimes(2);
    await act(async () => { await vi.advanceTimersByTimeAsync(10_000); }); // then after 10 s
    expect(isUp).toHaveBeenCalledTimes(3);
    await act(async () => { await vi.advanceTimersByTimeAsync(20_000); }); // then after 20 s: it is back
    expect(isUp).toHaveBeenCalledTimes(4);
    expect(result.current).toBe("up");
  });

  it("stops checking when the screen goes away", async () => {
    const isUp = useApiMode([true]);
    const { unmount } = renderHook(() => useConnection());
    await act(async () => { await vi.advanceTimersByTimeAsync(0); });

    unmount();
    await act(async () => { await vi.advanceTimersByTimeAsync(120_000); });

    expect(isUp).toHaveBeenCalledTimes(1);
  });
});

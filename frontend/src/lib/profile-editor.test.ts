import { describe, expect, it } from "vitest";
import { charCount, profileMessage } from "./profile-editor";

describe("profileMessage", () => {
  it("puts each backend code under its field in pt-BR", () => {
    expect(profileMessage("DISPLAY_NAME_REQUIRED").field).toBe("name");
    expect(profileMessage("BIO_TOO_LONG").field).toBe("bio");
    expect(profileMessage("SLUG_TAKEN")).toEqual({
      field: "slug",
      message: "Esse endereço já está em uso.",
    });
    expect(profileMessage("THEME_UNKNOWN").field).toBe("theme");
  });

  it("keeps the specific message of a known code even on a 5xx", () => {
    expect(profileMessage("SLUG_TAKEN", 503).field).toBe("slug");
  });

  it("offers a retry for a 5xx without a known code", () => {
    const down = profileMessage(undefined, 502);
    expect(down.field).toBe("form");
    expect(down.retry).toBe(true);
    expect(down.message).not.toMatch(/Algo deu errado/);
    expect(profileMessage(undefined, 400).retry).toBeUndefined();
  });

  it("falls back to a form-level message for anything else", () => {
    const unknown = profileMessage("WHATEVER", 500);
    expect(unknown.field).toBe("form");
    expect(unknown.message.length).toBeGreaterThan(0);
    expect(profileMessage(undefined, 429, 120).message).toContain("2 minutos");
  });
});

describe("charCount", () => {
  it("counts code points like the server", () => {
    expect(charCount("abc")).toBe(3);
    expect(charCount("\u{1F3AC}\u{1F3AC}")).toBe(2);
  });
});

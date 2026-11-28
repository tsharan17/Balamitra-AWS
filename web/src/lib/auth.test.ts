import { describe, expect, it } from "vitest";
import { decodeJwt, sessionFromToken } from "./auth";

const b64url = (o: unknown) => btoa(JSON.stringify(o)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const fake = (claims: unknown) => `${b64url({ alg: "none" })}.${b64url(claims)}.sig`;

describe("auth token handling", () => {
  it("reads groups, centre and expiry from the ID token", () => {
    const s = sessionFromToken(fake({ "cognito:username": "demo-supervisor", "cognito:groups": ["supervisor"], "custom:centre_id": "AWC-SHB-01", exp: 2000000000 }));
    expect(s.groups).toEqual(["supervisor"]);
    expect(s.centre).toBe("AWC-SHB-01");
    expect(s.expiresAt).toBe(2000000000000);
  });
  it("handles tokens without groups", () => {
    expect(sessionFromToken(fake({ exp: 1 })).groups).toEqual([]);
  });
  it("rejects malformed tokens", () => {
    expect(() => decodeJwt("nope")).toThrow();
  });
});

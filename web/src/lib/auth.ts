// Minimal Cognito sign-in (USER_PASSWORD_AUTH) straight against the Cognito API.
// The ID token is kept in memory only: closing or reloading the tab signs you out.
export const COGNITO = {
  region: "ap-southeast-2",
  clientId: (import.meta.env.VITE_COGNITO_CLIENT_ID as string | undefined) ?? "1bf1jdno74pqahv6oj19fq6cmg",
};

export interface Session { idToken: string; username: string; groups: string[]; centre: string | null; expiresAt: number }

export function decodeJwt(token: string): Record<string, unknown> {
  const part = token.split(".")[1];
  if (!part) throw new Error("bad token");
  const b64 = part.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(part.length / 4) * 4, "=");
  const bytes = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
  return JSON.parse(new TextDecoder().decode(bytes));
}

export function sessionFromToken(idToken: string): Session {
  const c = decodeJwt(idToken);
  const groups = Array.isArray(c["cognito:groups"]) ? (c["cognito:groups"] as string[]) : [];
  return {
    idToken,
    username: String(c["cognito:username"] ?? ""),
    groups,
    centre: typeof c["custom:centre_id"] === "string" ? (c["custom:centre_id"] as string) : null,
    expiresAt: Number(c.exp ?? 0) * 1000,
  };
}

export async function signIn(username: string, password: string): Promise<Session> {
  const res = await fetch(`https://cognito-idp.${COGNITO.region}.amazonaws.com/`, {
    method: "POST",
    headers: {
      "content-type": "application/x-amz-json-1.1",
      "x-amz-target": "AWSCognitoIdentityProviderService.InitiateAuth",
    },
    body: JSON.stringify({
      AuthFlow: "USER_PASSWORD_AUTH",
      ClientId: COGNITO.clientId,
      AuthParameters: { USERNAME: username, PASSWORD: password },
    }),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const type = String(data.__type ?? "");
    if (type.includes("NotAuthorized") || type.includes("UserNotFound")) throw new Error("Wrong username or password.");
    throw new Error("Sign-in failed. Try again.");
  }
  if (data.ChallengeName) throw new Error("This account needs a password reset by the admin.");
  return sessionFromToken(data.AuthenticationResult.IdToken);
}

import { describe, expect, it } from "vitest";
import { exportPKCS8, generateKeyPair } from "jose";
import { buscarCompra } from "../src/play";

describe("buscarCompra", () => {
  it("troca a conta de serviço por um token e consulta a compra", async () => {
    const { privateKey } = await generateKeyPair("RS256", { extractable: true });
    const conta = { client_email: "sa@proj.iam.gserviceaccount.com", private_key: await exportPKCS8(privateKey) };
    const urls: string[] = [];
    const buscar = (async (url: string, init?: RequestInit) => {
      urls.push(String(url));
      if (String(url).includes("oauth2")) {
        expect(String(init?.body)).toContain("assertion=");
        return new Response(JSON.stringify({ access_token: "tk", expires_in: 3600 }));
      }
      expect((init?.headers as Record<string, string>).authorization).toBe("Bearer tk");
      if (String(url).endsWith("/tokens/desconhecido")) return new Response("{}", { status: 404 });
      return new Response(JSON.stringify({ subscriptionState: "SUBSCRIPTION_STATE_ACTIVE" }));
    }) as typeof fetch;

    expect(await buscarCompra("br.com.plateview.app", "abc", conta, buscar)).toEqual({ subscriptionState: "SUBSCRIPTION_STATE_ACTIVE" });
    expect(urls[1]).toBe(
      "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/br.com.plateview.app/purchases/subscriptionsv2/tokens/abc",
    );
    expect(await buscarCompra("br.com.plateview.app", "desconhecido", conta, buscar)).toBeNull();
    // o token de acesso foi reaproveitado na segunda consulta
    expect(urls.filter((u) => u.includes("oauth2"))).toHaveLength(1);
  });
});

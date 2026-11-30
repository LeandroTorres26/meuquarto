"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useRef, useState, type FormEvent } from "react";
import { AlertBox } from "@/components/AlertBox";
import { FieldError } from "@/components/FieldError";
import { ApiError, saveProfile } from "@/lib/api-client";
import { ThemePreview } from "@/components/profile/ThemePreview";
import type { PublicItem } from "@/lib/profile-view";
import { normalizeSlug } from "@/lib/slug";
import { applyTheme } from "@/lib/theme";
import {
  BIO_MAX,
  NAME_MAX,
  NETWORK_DOWN,
  THEME_LABELS,
  charCount,
  profileMessage,
  type EditorError,
  type EditorField,
  type OwnProfile,
} from "@/lib/profile-editor";

type Toast = { kind: "ok" | "bad"; text: string };

const toError = (e: unknown): EditorError =>
  e instanceof ApiError ? profileMessage(e.code, e.status, e.retryAfterSeconds) : NETWORK_DOWN;

export function ProfileEditorScreen({
  initial,
  previewItems,
}: {
  initial: OwnProfile;
  previewItems: PublicItem[];
}) {
  const router = useRouter();
  const [saved, setSaved] = useState(initial);
  const [name, setName] = useState(initial.displayName);
  const [bio, setBio] = useState(initial.bio);
  const [slug, setSlug] = useState(initial.slug);
  // `saved.theme` colore o site todo e é salvo ao escolher; `viewed` é o escolhido agora, mostrado já
  // enquanto o save não termina.
  const [viewed, setViewed] = useState(initial.theme);
  const [themeNote, setThemeNote] = useState<string | null>(null);
  // Tema salvo para callbacks que vivem além da renderização (save lento, sair da página).
  const savedTheme = useRef(initial.theme);
  // Só a resposta da última escolha pode mudar o tema (escolhas podem ser mais rápidas que a API).
  const themeRequest = useRef(0);
  // Verdadeiro após falha que pode passar sozinha (servidor reiniciando, conexão perdida).
  const [canRetrySave, setCanRetrySave] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState<Partial<Record<EditorField, string>>>({});
  const [toast, setToast] = useState<Toast | null>(null);

  function fail(error: EditorError, fromSave = false) {
    setErrors({ [error.field]: error.message });
    setCanRetrySave(fromSave && Boolean(error.retry));
    if (error.field === "form") setToast({ kind: "bad", text: error.message });
  }

  function pickTheme(id: string) {
    setViewed(id);
    setErrors((current) => ({ ...current, theme: undefined }));
    applyTheme(id);
    void saveTheme(id);
  }

  // O tema é salvo à parte: os outros campos mantêm o valor salvo, então edições não salvas de nome
  // ou bio nem são enviadas nem perdidas.
  async function saveTheme(id: string) {
    const request = ++themeRequest.current;
    setThemeNote(null);
    try {
      const result = await saveProfile({
        displayName: saved.displayName,
        bio: saved.bio,
        slug: saved.slug,
        theme: id,
      });
      if (request !== themeRequest.current) return;
      savedTheme.current = result.theme;
      setSaved((current) => ({ ...current, theme: result.theme }));
      setThemeNote(`Tema ${THEME_LABELS[result.theme] ?? result.theme} salvo.`);
      router.refresh();
    } catch (e) {
      if (request !== themeRequest.current) return;
      applyTheme(savedTheme.current);
      setViewed(savedTheme.current);
      const error = toError(e);
      setErrors({ theme: error.message });
    }
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void submit();
  }

  async function submit() {
    if (saving) return;
    setSaving(true);
    setErrors({});
    setCanRetrySave(false);
    setToast(null);
    try {
      const result = await saveProfile({
        displayName: name,
        bio,
        slug: normalizeSlug(slug),
        theme: savedTheme.current,
      });
      setSaved(result);
      setName(result.displayName);
      setBio(result.bio);
      setSlug(result.slug);
      savedTheme.current = result.theme;
      applyTheme(result.theme);
      setViewed(result.theme);
      setToast({ kind: "ok", text: "Perfil salvo." });
      router.refresh();
    } catch (e) {
      fail(toError(e), true);
    } finally {
      setSaving(false);
    }
  }

  const bad = (field: EditorField) => Boolean(errors[field]);
  const bioCount = charCount(bio);

  return (
    <div className="cols-aside">
      <form className="form-groups" aria-label="Dados do perfil" onSubmit={onSubmit}>
        {errors.form && <AlertBox>{errors.form}</AlertBox>}

        <fieldset className="fieldset">
          <legend className="t-h3">Nome</legend>
          <div className="field">
            <label className="label" htmlFor="nome">
              Nome
            </label>
            <input
              id="nome"
              className={`input${bad("name") ? " input--error" : ""}`}
              value={name}
              onChange={(e) => setName(e.target.value)}
              maxLength={NAME_MAX * 2}
              autoComplete="name"
              required
              aria-invalid={bad("name") || undefined}
              aria-describedby="nome-erro"
            />
            <FieldError id="nome-erro">{errors.name}</FieldError>
          </div>
        </fieldset>

        <fieldset className="fieldset">
          <legend className="t-h3">Sobre você</legend>
          <div className="field">
            <div className="row row--between">
              <label className="label" htmlFor="bio">
                Bio
              </label>
              <span className="t-cap" aria-live="polite">
                {bioCount} de {BIO_MAX}
              </span>
            </div>
            <textarea
              id="bio"
              className={`input${bad("bio") ? " input--error" : ""}`}
              rows={3}
              style={{ resize: "vertical" }}
              value={bio}
              onChange={(e) => setBio(e.target.value)}
              aria-invalid={bad("bio") || undefined}
              aria-describedby="bio-erro"
            />
            <FieldError id="bio-erro">{errors.bio}</FieldError>
          </div>
        </fieldset>

        <fieldset className="fieldset">
          <legend className="t-h3">Endereço</legend>
          <div className="field">
            <label className="label" htmlFor="slug">
              Link do perfil
            </label>
            <div className={`prefixed${bad("slug") ? " prefixed--error" : ""}`}>
              <span aria-hidden="true">meuquarto.com.br/</span>
              <input
                id="slug"
                className="input"
                value={slug}
                onChange={(e) => setSlug(e.target.value)}
                autoCapitalize="none"
                autoCorrect="off"
                spellCheck={false}
                maxLength={64}
                required
                aria-invalid={bad("slug") || undefined}
                aria-describedby="slug-erro slug-h"
              />
            </div>
            <FieldError id="slug-erro">{errors.slug}</FieldError>
            <p id="slug-h" className="help">
              Se mudar, o link antigo para de funcionar.
            </p>
          </div>
        </fieldset>

        <div className="actions">
          <button
            type="submit"
            className={`mq-btn mq-btn--primary${saving ? " is-loading" : ""}`}
            disabled={saving}
            aria-busy={saving}
          >
            Salvar perfil
            {saving && <span className="mq-spinner" aria-hidden="true" />}
          </button>
          {canRetrySave && !saving ? (
            <button
              type="button"
              className="mq-btn mq-btn--secondary"
              onClick={() => void submit()}
            >
              Tentar de novo
            </button>
          ) : null}
          <div aria-live="polite" role="status">
            {toast && (
              <div className="mq-toast">
                <span>
                  <strong>{toast.kind === "ok" ? "Pronto." : "Ops."}</strong> {toast.text}
                </span>
              </div>
            )}
          </div>
        </div>
      </form>

      <section className="stack" aria-labelledby="tema-h">
        <div className="pair-2">
          <h2 id="tema-h" className="t-h3">
            Tema
          </h2>
          <p className="help">Muda as cores do site todo e já fica salvo.</p>
        </div>
        <div
          className="grid"
          role="radiogroup"
          aria-labelledby="tema-h"
          style={{ gridTemplateColumns: "repeat(2, minmax(0, 1fr))", gap: "var(--space-3)" }}
        >
          {saved.themes.map((id) => (
            <label className="theme-opt" key={id}>
              <input
                type="radio"
                name="tema"
                value={id}
                checked={viewed === id}
                onChange={() => pickTheme(id)}
              />
              <div className="swatch" data-theme={id} aria-hidden="true">
                <span className="swatch__poster" />
                <span className="swatch__aa">AA</span>
                <span className="swatch__bar" />
                <span className="swatch__lamp" />
              </div>
              <span className="t-label">{THEME_LABELS[id] ?? id}</span>
            </label>
          ))}
        </div>
        <FieldError id="tema-erro">{errors.theme}</FieldError>
        <ThemePreview
          theme={viewed}
          name={name.trim() || saved.slug}
          slug={normalizeSlug(slug) || saved.slug}
          bio={bio}
          label={`Prévia do tema ${THEME_LABELS[viewed] ?? viewed}`}
          items={previewItems}
        />
        <p className="help" role="status">
          {themeNote ? `${themeNote} ` : null}
          <Link href={`/${saved.slug}`}>Ver meu perfil</Link>
        </p>
      </section>
    </div>
  );
}

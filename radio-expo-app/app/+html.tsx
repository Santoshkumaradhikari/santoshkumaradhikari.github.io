import { ScrollViewStyleReset } from "expo-router/html";
import type { PropsWithChildren } from "react";

// Root HTML for the static web build.
export default function Root({ children }: PropsWithChildren) {
  return (
    <html lang="en">
      <head>
        <meta charSet="utf-8" />
        <meta httpEquiv="X-UA-Compatible" content="IE=edge" />
        <meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no" />
        <title>Nepal FM Radio · 207 stations</title>
        <meta name="description" content="Listen to 207 Nepali FM and online radio stations, each with checked stream links that switch automatically when one fails." />
        <meta name="theme-color" content="#0A0A0B" />
        <ScrollViewStyleReset />
      </head>
      <body>{children}</body>
    </html>
  );
}

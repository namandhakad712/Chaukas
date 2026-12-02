import { Nav } from "@/components/site/nav";
import { Hero } from "@/components/site/hero";
import { Analysis } from "@/components/site/analysis";
import { Tokens } from "@/components/site/tokens";
import { ComponentsGallery } from "@/components/site/components-gallery";
import { Signals } from "@/components/site/signals";
import { Editorial } from "@/components/site/editorial";
import { AppUI } from "@/components/site/app/app-ui";
import { SourceArchive } from "@/components/site/source-archive";
import { Footer } from "@/components/site/footer";

export default function Home() {
  return (
    <div className="flex min-h-screen flex-col">
      <Nav />
      <main>
        <Hero />
        <Analysis />
        <Tokens />
        <ComponentsGallery />
        <Signals />
        <Editorial />
        <AppUI />
        <SourceArchive />
      </main>
      <Footer />
    </div>
  );
}

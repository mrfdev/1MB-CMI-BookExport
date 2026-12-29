package com.mrfloris.exportbook;

/** Only plugin-owned labels are translated. Never rewrite a filename, identifier or command. */
final class Dutch {
    private Dutch() { }

    static String label(String key) {
        return switch (key) {
            case "BookExport admin status" -> "BookExport-beheer";
            case "BookExport runtime diagnostics" -> "BookExport-systeemgegevens";
            case "BookExport workflow diagnostics" -> "BookExport-werkstroom";
            case "Held-book diagnostics" -> "Gegevens van het boek in je hand";
            case "CMI integration diagnostics" -> "CMI-integratie";
            case "BookExport preview (no file written)" -> "BookExport-voorbeeld (niets opgeslagen)";
            case "BookExport draft review" -> "Concept beoordelen";
            case "BookExport manifest history" -> "Publicatiegeschiedenis";
            case "Material" -> "Materiaal";
            case "Supported book" -> "Ondersteund boek";
            case "Signed" -> "Ondertekend";
            case "Has title" -> "Heeft een titel";
            case "Has author" -> "Heeft een auteur";
            case "Version" -> "Versie";
            case "Artifact" -> "Pluginbestand";
            case "Config" -> "Configuratie";
            case "Config version" -> "Configuratieversie";
            case "Java target" -> "Java-doelversie";
            case "Paper target", "Paper release target" -> "Paper-doelversie";
            case "Compatibility mode" -> "Compatibiliteitsmodus";
            case "Workflow", "Workflow mode" -> "Werkstroom";
            case "Output profile", "Output mode" -> "Uitvoerprofiel";
            case "Approval policy" -> "Goedkeuringsbeleid";
            case "Collision default", "Publish collision default" -> "Bij gelijke bestandsnamen";
            case "Filename candidate" -> "Voorgestelde bestandsnaam";
            case "Destination" -> "Bestemming";
            case "Pages" -> "Pagina’s";
            case "UTF-16 units" -> "UTF-16-eenheden";
            case "Pagination" -> "Paginering";
            case "Published directory writable" -> "Publicatiemap beschrijfbaar";
            case "Published directory" -> "Publicatiemap";
            case "Page marker" -> "Paginamarkering";
            case "Document header" -> "Documentkop";
            case "Reminder" -> "Herinnering";
            case "Last failure" -> "Laatste fout";
            case "Transactions" -> "Transacties";
            case "Recovery journal" -> "Herstellogboek";
            case "Manifest integrity" -> "Integriteit van manifesten";
            case "Manifest outcomes" -> "Publicatieresultaten";
            case "Draft manifests" -> "Conceptmanifesten";
            case "History" -> "Geschiedenis";
            case "Staged" -> "Concepten";
            case "Published" -> "Gepubliceerd";
            case "Archive" -> "Archief";
            case "Backups" -> "Back-ups";
            case "Debug logging" -> "Diagnostische logboekregistratie";
            case "Retention days" -> "Bewaartermijn in dagen";
            case "Restricted markup" -> "Beperkte opmaak";
            case "CMI refresh" -> "CMI herladen";
            case "Component copies" -> "Componentkopieën";
            case "explicit approval required" -> "uitdrukkelijke goedkeuring vereist";
            case "implicit publisher approval allowed" -> "de uitgever mag bij publicatie goedkeuren";
            case "none" -> "geen";
            case "page" -> "pagina";
            case "not installed (optional)" -> "niet geïnstalleerd (optioneel)";
            case "clear" -> "geen openstaande meldingen";
            case "not installed" -> "niet geïnstalleerd";
            case "disabled" -> "uitgeschakeld";
            case "Run /cmi reload only after publication is complete" ->
                    "Gebruik /cmi reload pas als de publicatie klaar is";
            case "No manifest records found" -> "Geen manifesten gevonden";
            default -> key;
        };
    }

    static String error(String message) {
        if (message.startsWith("Usage: ")) return "Gebruik: " + message.substring(7);
        if (message.startsWith("You need bookexport.")) {
            int end = message.indexOf(" to ", 9);
            if (end > 9) return "Je hebt de toestemming " + message.substring(9, end) + " nodig.";
        }
        if (message.startsWith("Please wait ") && message.contains(" second(s)")) {
            return "Wacht nog " + message.substring(12, message.indexOf(" second(s)")) + " seconden.";
        }
        if (message.equals("none")) return label(message);
        if (message.startsWith("Incomplete revision ") && message.contains(". Preserve staging and archive.")) {
            String pair = message.substring("Incomplete revision ".length(), message.indexOf(". Preserve staging and archive."));
            return "Onvolledige koppeling van " + pair.replace(" to ", " naar ")
                    + ". Bewaar concepten en archief. Vergelijk de koppeling, aanmaakmarkering en beide manifesten met een vertrouwde reservekopie.";
        }
        if (message.startsWith("Validation failed. ")) {
            return "De instellingen zijn ongeldig. " + message.substring("Validation failed. ".length());
        }
        for (Template template : TEMPLATES) {
            if (message.startsWith(template.prefix) && message.endsWith(template.suffix)
                    && message.length() > template.prefix.length() + template.suffix.length()) {
                String value = message.substring(template.prefix.length(), message.length() - template.suffix.length());
                return template.translation.formatted(value);
            }
        }
        return switch (message) {
            case "The held book has no pages to export." -> "Het boek heeft geen pagina’s om te exporteren.";
            case "BookExport is still starting. Please try again shortly." ->
                    "BookExport wordt gestart. Probeer het zo opnieuw.";
            case "The held item does not contain valid book data.", "Unable to read the held book metadata." ->
                    "De gegevens van het boek in je hand zijn ongeldig of onleesbaar.";
            case "A verified player UUID is required to access your drafts.",
                 "A verified player UUID is required to export a held book." ->
                    "Voor deze actie is een gecontroleerde speler-UUID nodig.";
            case "Hold the updated book and use /bookexport revise <staged-file>." ->
                    "Houd de nieuwe versie vast en gebruik /bookexport revise <staged-file>.";
            case "This book has no signed title. Repeat the command with a title." ->
                    "Dit boek heeft geen ondertekende titel. Geef een titel mee aan het commando.";
            case "The configured filename template produced an empty filename." ->
                    "Het ingestelde patroon leverde een lege bestandsnaam op.";
            case "The generated filename left its configured workflow directory." ->
                    "De bestandsnaam valt buiten de ingestelde map.";
            case "Too many files already use this filename." -> "Te veel bestanden gebruiken deze naam al.";
            case "Specify a staged .txt filename to publish.", "The staged filename must be one plain .txt filename.",
                 "The staged filename is not valid on this filesystem." ->
                    "Geef één geldige .txt-bestandsnaam uit de conceptmap op, zonder pad.";
            case "The original draft name cannot be reused." ->
                    "De oorspronkelijke conceptnaam kan niet opnieuw worden gebruikt.";
            case "A numeric page cannot be followed by another list argument." ->
                    "Na het paginanummer mag geen extra argument staan.";
            case "List scope must be published, staged, archive, or backups." ->
                    "Kies published, staged, archive of backups.";
            case "Use /bookexport help debug to see available diagnostics." ->
                    "Gebruik /bookexport help debug voor de beschikbare controles.";
            case "Transaction ID must be a complete UUID." -> "Gebruik de volledige UUID van de transactie.";
            case "Invalid draft version. Review the draft again.", "Draft changed during preview. Review it again.",
                 "This draft or its review decision has changed. Review it again before continuing.",
                 "The draft changed during the markup scan. Review it again." ->
                    "Het concept of de beoordeling is gewijzigd of ongeldig. Controleer het concept opnieuw.";
            case "This draft was superseded. Review its latest revision instead." ->
                    "Dit concept is vervangen. Beoordeel de nieuwste versie.";
            case "The restored draft changed. Only the exact recorded bytes can be approved." ->
                    "Het herstelde concept is gewijzigd. Alleen de oorspronkelijke inhoud mag worden goedgekeurd.";
            case "This draft has requested changes and may not be published." ->
                    "Er zijn wijzigingen gevraagd. Dit concept mag nog niet worden gepubliceerd.";
            case "This draft requires explicit approval. Review and approve it first." ->
                    "Dit concept vereist uitdrukkelijke goedkeuring. Beoordeel het en keur het eerst goed.";
            case "Draft integrity is content_changed. Review and approve the changed bytes first.",
                 "The staged draft no longer matches the reviewed checksum. Approve its current bytes first." ->
                    "De inhoud is gewijzigd. Controleer de huidige inhoud en keur deze eerst goed.";
            case "Unable to verify draft ownership." -> "De eigenaar van het concept kon niet worden vastgesteld.";
            case "Unable to verify draft revision status.", "Cannot safely lock the workflow for revision." ->
                    "De conceptversie kan nu niet veilig worden gewijzigd. Controleer de versie en de opslag.";
            case "Unable to verify revision history. Preserve staging and archive. Check the revision links, creation markers, manifests and recovery journal before retrying." ->
                    "De versiegeschiedenis kon niet worden gecontroleerd. Bewaar concepten en archief. Controleer eerst de koppelingen, aanmaakmarkeringen, manifesten en het herstellogboek.";
            case "Revision is blocked pending publication recovery. Contact staff." ->
                    "Publicatieherstel blokkeert deze wijziging. Neem contact op met het team.";
            case "Revision was interrupted. Ask staff to inspect both drafts and the revision link before retrying." ->
                    "Het bewerken is onderbroken. Laat beide concepten en hun koppeling nakijken voordat je het opnieuw probeert.";
            case "Markup scan requires a staged file of at most 8 MiB." ->
                    "De opmaakcontrole vereist een concept van maximaal 8 MiB.";
            case "Unable to scan this draft as UTF-8. Review the file manually." ->
                    "Dit concept is niet leesbaar als UTF-8. Controleer het bestand handmatig.";
            case "Unable to verify the workflow storage limit." -> "De opslaglimiet kon niet worden gecontroleerd.";
            case "This file exceeds the supported export size." -> "Dit bestand is te groot om te exporteren.";
            case "Choose an archive or replacement backup to restore." ->
                    "Kies een archiefbestand of een reservekopie om te herstellen.";
            case "A recovery journal blocks this restore. Inspect recovery before continuing." ->
                    "Het herstellogboek blokkeert deze actie. Controleer eerst het logboek.";
            case "Could not verify or stage this restore. Inspect history and staging before retrying." ->
                    "Herstellen is mislukt. Controleer de geschiedenis en de conceptmap voordat je het opnieuw probeert.";
            case "No matching restore file was found." -> "Geen passend herstelbestand gevonden.";
            case "Restore requires a unique, finalized publication record.",
                 "No finalized BookExport publication records this file." ->
                    "Herstel vereist precies één afgeronde publicatie voor dit bestand.";
            case "Restore source differs from its recorded checksum. Inspect history first." ->
                    "De controlesom van het herstelbestand wijkt af. Controleer eerst de geschiedenis.";
            case "The recorded publication filename is invalid." -> "De vastgelegde publicatienaam is ongeldig.";
            case "The original live file is missing. A restore requires a replacement target." ->
                    "Het oorspronkelijke bestand ontbreekt. Herstellen vereist een bestaand doelbestand.";
            case "The original live filename exceeds the staging filename limit." ->
                    "De oorspronkelijke bestandsnaam is te lang voor de conceptmap.";
            case "A restore must use replace to back up the original live file first.",
                 "Use explicit replace for a verified restore." ->
                    "Gebruik voor herstel uitdrukkelijk replace zodat eerst een reservekopie wordt gemaakt.";
            case "Only finalized publications older than the retention period qualify." ->
                    "Alleen afgeronde publicaties waarvan de bewaartermijn is verstreken komen in aanmerking.";
            case "A retained copy already exists. Inspect it before continuing." ->
                    "Er is al een bewaarde kopie. Controleer deze eerst.";
            case "Unable to verify all files. Preserve the workflow and check storage." ->
                    "Niet alle bestanden konden worden gecontroleerd. Bewaar alle gegevens en controleer de opslag.";
            case "Retention incomplete. Preserve all originals and retained copies. Inspect the retained folder before trying again." ->
                    "Het verplaatsen is onderbroken. Bewaar alle originelen en kopieën en controleer eerst de bewaarmap.";
            case "Unable to inspect manifest history. Check the server log.",
                 "Unable to list manifest history. Check the server log.",
                 "Unable to inspect manifest sidecars. Check the server log." ->
                    "De manifesten konden niet worden gelezen. Controleer het serverlogboek.";
            case "Unable to access the staged file. Check the server log.",
                 "Unable to verify the draft or workflow directories. Check the server log." ->
                    "Het concept of de mappen konden niet worden gecontroleerd. Bekijk het serverlogboek.";
            case "Another BookExport writer is currently using this published destination. Wait for that publication to finish, then retry." ->
                    "Een andere publicatie gebruikt deze map. Wacht tot deze klaar is en probeer het opnieuw.";
            case "Unable to prepare the reviewed publication. No live file was changed.",
                 "Unable to establish the cross-process publication lock; no publication transaction was started and no live file was changed.",
                 "Unable to durably prepare publication; no backup or live mutation was authorized." ->
                    "De publicatie kon niet veilig worden voorbereid. Het doelbestand is niet gewijzigd.";
            case "Publication is blocked because the recovery journal contains unreadable records. A recovery auditor must inspect it first.",
                 "This draft or planned live filename has an unresolved publication transaction. Do not retry it until a recovery auditor reconciles the journal.",
                 "Publication stopped with an unresolved transaction. The live outcome may be uncertain; do not retry before recovery review.",
                 "Publication stopped before the live commit, but a durable transaction remains for backup/checksum review. Do not retry it yet.",
                 "Workflow operation failed. Inspect the server log and recovery journal before retrying." ->
                    "De actie is gestopt. Controleer het serverlogboek, het herstellogboek en de bestanden. Probeer het nog niet opnieuw.";
            case "The filesystem write may have completed, but its cross-process publication lock did not release cleanly. Do not retry until an administrator inspects the destination and restarts BookExport." ->
                    "Het schrijven is mogelijk voltooid. Laat een beheerder eerst de bestemming controleren en BookExport herstarten.";
            case "Hold a written book or book and quill in your main hand." ->
                    "Houd een geschreven boek of een boek en veer in je hoofdhand.";
            case "Hold a written book or book and quill in your offhand." ->
                    "Houd een geschreven boek of een boek en veer in je andere hand.";
            case "Only a player can export a held book.", "Preview requires a player-held book.",
                 "Export preview requires a player-held book.", "Book diagnostics require a player-held item." ->
                    "Dit commando vereist een speler met een boek in de hand.";
            case "Only a player can view personal drafts." -> "Alleen spelers kunnen hun eigen concepten bekijken.";
            case "Unknown command. Use /bookexport help or /bookexport stage My Title." ->
                    "Onbekend commando. Gebruik /bookexport help of /bookexport stage Mijn Titel.";
            case "Unknown help topic. Use /bookexport help." -> "Onbekend onderwerp. Gebruik /bookexport help.";
            case "This help topic is unavailable." -> "Dit onderwerp is niet beschikbaar.";
            case "No list scopes available." -> "Er zijn geen lijsten beschikbaar.";
            case "Unknown review inbox filter." -> "Onbekend filter voor de beoordelingslijst.";
            case "Page must be a positive number.", "History page must be a positive number.",
                 "List page must be a positive number.", "Recovery page must be a positive number." ->
                    "Vul een positief paginanummer in.";
            case "Manifest ID must be a complete UUID." -> "Gebruik de volledige UUID van het manifest.";
            case "Player must be a complete server UUID." -> "Gebruik de volledige server-UUID van de speler.";
            case "Use UTC dates in YYYY-MM-DD format." -> "Gebruik UTC-datums in de vorm JJJJ-MM-DD.";
            case "History start date must not follow the end date." -> "De begindatum ligt na de einddatum.";
            case "No verified, editable draft of yours matches that filename." ->
                    "Er is geen bewerkbaar concept van jou met die bestandsnaam.";
            case "The selected draft has changed. Check your drafts again." ->
                    "Het gekozen concept is gewijzigd. Bekijk je concepten opnieuw.";
            case "This draft has been superseded. Revise the newest draft instead." ->
                    "Dit concept is vervangen. Bewerk de nieuwste versie.";
            case "The workflow text file limit has been reached. Contact staff." ->
                    "Het maximale aantal bestanden is bereikt. Neem contact op met het team.";
            case "This export would exceed the workflow storage limit. Contact staff." ->
                    "Deze export past niet meer in de opslagruimte. Neem contact op met het team.";
            case "BookExport is busy. Please try again later." -> "BookExport is bezig. Probeer het later opnieuw.";
            case "Configuration changed. Repeat the command with the new settings." ->
                    "De instellingen zijn gewijzigd. Voer het commando opnieuw uit.";
            case "Configuration reload failed; the previous runtime settings remain active." ->
                    "Herladen mislukt. De vorige instellingen blijven actief.";
            case "Confirmation expired or invalid. Preview this action again.", "Invalid confirmation. Preview this action again." ->
                    "De bevestiging is verlopen of ongeldig. Bekijk de actie opnieuw.";
            case "The selected files changed. Preview this action again." ->
                    "De geselecteerde bestanden zijn gewijzigd. Bekijk de actie opnieuw.";
            case "Pruning is disabled. Configure retention-days first." ->
                    "Opschonen staat uit. Stel eerst retention-days in.";
            case "Resolve the publication recovery journal before retention." ->
                    "Controleer eerst het herstellogboek voor publicaties.";
            case "Only a complete, verified native draft can be discarded." ->
                    "Alleen een volledig, gecontroleerd BookExport-concept kan worden verplaatst.";
            case "Keep the full revision chain together. This record cannot be removed." ->
                    "Bewaar alle versies bij elkaar. Dit bestand kan niet worden verplaatst.";
            default -> "Controleer de melding voordat je verdergaat. " + message;
        };
    }

    private record Template(String prefix, String suffix, String translation) { }

    private static final Template[] TEMPLATES = {
            new Template("No staged draft named ", " was found.", "Geen concept met de naam %s gevonden."),
            new Template("A published file already uses ", ". Choose unique or ask a trusted administrator to replace it.",
                    "%s bestaat al. Kies unique of vraag een bevoegde beheerder om het bestand te vervangen."),
            new Template("Nothing currently exists to replace for ", ". Publish it with fail or unique instead.",
                    "Er is geen bestand om te vervangen voor %s. Gebruik fail of unique."),
            new Template("Multiple case-insensitive files match ", "; resolve the ambiguity manually.",
                    "Meerdere bestandsnamen komen overeen met %s. Controleer hoofdletters en kleine letters."),
            new Template("No manifest history record uses ID ", ".", "Geen publicatie gevonden met ID %s."),
            new Template("No unique recovery journal uses transaction ID ", ".", "Geen unieke herstelmelding gevonden voor %s."),
            new Template("The generated file exceeds the export limit of ", " UTF-8 bytes.",
                    "Het bestand is groter dan de limiet van %s UTF-8-bytes."),
            new Template("Unable to list ", ". Check the server log.", "Kan %s niet tonen. Controleer het serverlogboek."),
            new Template("Unable to write the ", " file. Check the server log.",
                    "Schrijven naar %s is mislukt. Controleer het serverlogboek."),
            new Template("Publication artifact is missing: ", "", "Publicatiebestand ontbreekt: %s"),
            new Template("A metadata companion already reserves the planned filename ", ".",
                    "Bijbehorende metadata reserveren de bestandsnaam %s al."),
            new Template("A different case-insensitive file claimed the publication artifact ", ".",
                    "Een bestand met andere hoofdletters heeft de naam %s al in gebruik."),
            new Template("The planned filename ", " was claimed before its transaction phase completed.",
                    "Het bestand %s is al in gebruik. Controleer het herstellogboek."),
            new Template("The planned filename ", " was claimed while committing it; the existing file was kept.",
                    "Het bestand %s is al in gebruik. Het bestaande bestand is bewaard.")
    };
}

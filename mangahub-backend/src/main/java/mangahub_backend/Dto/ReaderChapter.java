package mangahub_backend.Dto;

import java.util.List;

// Os ids dos capítulos vizinhos são null quando não existem
public record ReaderChapter(
        int id,
        String name,
        int mangaId,
        String mangaTitle,
        List<String> pages,
        int lastPageRead,
        boolean read,
        Integer previousChapterId,
        Integer nextChapterId) {
}

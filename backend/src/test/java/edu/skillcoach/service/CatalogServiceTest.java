package edu.skillcoach.service;

import java.util.List;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.CatalogRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogServiceTest {
    @Test void filtersTopicsBySubject() {
        var repo=mock(CatalogRepository.class);
        when(repo.topics()).thenReturn(List.of(new Topic(1,1,"Java","a"),new Topic(2,2,"DSA","b")));
        assertEquals(1,new CatalogService(repo).topics(1L).size());
        assertEquals(2,new CatalogService(repo).topics(null).size());
    }
    @Test void missingUpdateIs404() {
        var service=new CatalogService(mock(CatalogRepository.class));
        assertEquals(404,assertThrows(ApiException.class,()->service.deleteTopic(9)).status());
    }
    @Test void storesKeywordsWithNewQuestion() {
        var repo=mock(CatalogRepository.class);
        var x=new QuestionInput(1,"prompt","reference","beginner",List.of("a","b","c","d"));
        when(repo.addQuestion(x)).thenReturn(7L);
        assertEquals(7,new CatalogService(repo).addQuestion(x));
        verify(repo).keywords(7,x.keywords());
    }
}

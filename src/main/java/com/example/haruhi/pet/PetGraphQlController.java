package com.example.haruhi.pet;

import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/** 毛孩的 GraphQL 查詢，schema 見 resources/graphql/pet.graphqls；可搜尋、篩選、排序的欄位見 PetQry／PetBase 的標註。 */
@Controller
public class PetGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("petId", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public PetGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<PetQry> pets(@Arguments ListArgs args) {
        return listQuery.query(PetQry.class, args, DEFAULT_SORT);
    }
}

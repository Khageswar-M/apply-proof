import {
  Pagination,
  PaginationContent,
  PaginationEllipsis,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from "../../../../../ui/pagination";

const PaginationControls = ({
  currentPage,
  totalPages,
  onPageChange,
}) => {
  const safeTotalPages = Math.max(0, Number(totalPages) || 0);
  const safeCurrentPage = Math.min(
    safeTotalPages,
    Math.max(1, Number(currentPage) || 1)
  );

  if (safeTotalPages <= 1) return null;

  const handlePageChange = (event, page) => {
    event.preventDefault();

    if (
      page < 1 ||
      page > safeTotalPages ||
      page === safeCurrentPage
    ) {
      return;
    }

    onPageChange(page);
  };

  const getVisiblePages = () => {
    if (safeTotalPages <= 5) {
      return Array.from(
        { length: safeTotalPages },
        (_, index) => index + 1
      );
    }

    const pages = [1];

    if (safeCurrentPage > 3) {
      pages.push("left-ellipsis");
    }

    const start = Math.max(2, safeCurrentPage - 1);
    const end = Math.min(
      safeTotalPages - 1,
      safeCurrentPage + 1
    );

    for (let page = start; page <= end; page++) {
      pages.push(page);
    }

    if (safeCurrentPage < safeTotalPages - 2) {
      pages.push("right-ellipsis");
    }

    pages.push(safeTotalPages);

    return pages;
  };

  return (
    <div id="pagination-comp" className="flex w-full justify-center pt-5 pb-2">
      <Pagination>
        <PaginationContent>
          {safeCurrentPage > 1 && (
            <PaginationItem>
              <PaginationPrevious
                href="#"
                onClick={(event) =>
                  handlePageChange(event, safeCurrentPage - 1)
                }
              />
            </PaginationItem>
          )}

          {getVisiblePages().map((page) => {
            if (typeof page === "string") {
              return (
                <PaginationItem key={page}>
                  <PaginationEllipsis />
                </PaginationItem>
              );
            }

            return (
              <PaginationItem key={page}>
                <PaginationLink
                  href="#"
                  isActive={safeCurrentPage === page}
                  aria-label={`Go to page ${page}`}
                  aria-current={
                    safeCurrentPage === page ? "page" : undefined
                  }
                  onClick={(event) =>
                    handlePageChange(event, page)
                  }
                >
                  {page}
                </PaginationLink>
              </PaginationItem>
            );
          })}

          {safeCurrentPage < safeTotalPages && (
            <PaginationItem>
              <PaginationNext
                href="#"
                onClick={(event) =>
                  handlePageChange(event, safeCurrentPage + 1)
                }
              />
            </PaginationItem>
          )}
        </PaginationContent>
      </Pagination>
    </div>
  );
};

export default PaginationControls;